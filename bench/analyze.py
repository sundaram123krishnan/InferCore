#!/usr/bin/env python3
"""Analyse the on-device retrieval benchmark (stdlib only).

Inputs (pulled from the phone into out/):
  device.txt, stages.csv, embeddings.csv, fresh.csv, live_cache.csv
plus queries.tsv and workload.txt from this directory.

Produces results.md with:
  1. per-stage latency of an uncached retrieval call (mean, SD, 95% CI, median, p95)
  2. live-cache results at the default configuration (32 entries, tau = 0.96)
  3. a validated trace-driven replay of the cache policy, swept over capacity,
     similarity threshold and query-repetition pattern, with reuse agreement@4.
"""
import csv
import math
import random
import re
import statistics as st
import sys
from collections import OrderedDict, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE / "out"

T_975 = {1: 12.706, 2: 4.303, 3: 3.182, 4: 2.776, 5: 2.571, 6: 2.447, 7: 2.365, 8: 2.306, 9: 2.262,
         10: 2.228, 12: 2.179, 15: 2.131, 20: 2.086, 25: 2.060, 30: 2.042}


def t975(df):
    if df <= 0:
        return float("nan")
    if df in T_975:
        return T_975[df]
    if df > 30:
        return 1.96
    return T_975[max(k for k in T_975 if k <= df)]


def summary(xs):
    xs = [x for x in xs if x is not None]
    n = len(xs)
    if n == 0:
        return None
    mean = st.fmean(xs)
    sd = st.stdev(xs) if n > 1 else 0.0
    half = t975(n - 1) * sd / math.sqrt(n) if n > 1 else 0.0
    s = sorted(xs)
    p95 = s[min(n - 1, math.ceil(0.95 * n) - 1)]
    return dict(n=n, mean=mean, sd=sd, lo=mean - half, hi=mean + half, median=st.median(s), p95=p95)


def fmt(sm, unit="ms", digits=2):
    if sm is None:
        return "—"
    d = digits
    return (f"{sm['mean']:.{d}f} ± {sm['sd']:.{d}f} {unit} (95% CI {sm['lo']:.{d}f}–{sm['hi']:.{d}f}; "
            f"median {sm['median']:.{d}f}, p95 {sm['p95']:.{d}f}; n={sm['n']})")


def fnum(v):
    return float(v) if v not in ("", None) else None


# ── inputs ──────────────────────────────────────────────────────────────────

def load_queries():
    rows = {}
    for line in (HERE / "queries.tsv").read_text().splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        qid, kind, src, text = line.split("\t")
        rows[qid] = dict(id=qid, kind=kind, src=src, text=text)
    return rows


def normalise(q):  # mirrors InMemoryRetrievalCache.normalise (after SearchDocumentsUseCase's trim)
    return re.sub(r"\s+", " ", q.strip().lower())


def load_embeddings():
    emb = {}
    with open(OUT / "embeddings.csv") as f:
        for row in csv.reader(f):
            emb[row[0]] = [float(x) for x in row[1:]]
    return emb


def load_fresh():
    fresh = {}
    with open(OUT / "fresh.csv") as f:
        for row in csv.reader(f):
            fresh[row[0]] = [c for c in row[1].split(";") if c] if len(row) > 1 else []
    return fresh


def dot(a, b):
    return sum(x * y for x, y in zip(a, b))


# ── cache replay: a line-for-line model of InMemoryRetrievalCache + SearchDocumentsUseCase ──

def replay(sequence, queries, emb, fresh, capacity, tau):
    """Returns a list of (qid, outcome, served_from_qid)."""
    entries = OrderedDict()  # key -> (qid, embedding); move_to_end == access-ordered LinkedHashMap
    out = []
    for qid in sequence:
        q = queries[qid]
        key = normalise(q["text"])
        if key in entries:  # cache.exact(): a get() refreshes LRU order
            entries.move_to_end(key)
            out.append((qid, "exact_hit", entries[key][0]))
            continue
        text_qid = qid if q["kind"] != "repeat" else q["src"]
        e = emb[text_qid]
        best = None
        for k, (cq, ce) in entries.items():  # cache.nearest(): iterating values does not touch LRU order
            s = dot(e, ce)
            if best is None or s > best[0]:
                best = (s, cq)
        if best is not None and best[0] >= tau:
            out.append((qid, "semantic_hit", best[1]))
            continue
        entries[key] = (text_qid, e)  # cache.put()
        entries.move_to_end(key)
        while len(entries) > capacity:
            entries.popitem(last=False)
        out.append((qid, "miss", None))
    return out


def agreement(a, b):
    if not a and not b:
        return 1.0
    return len(set(a) & set(b)) / max(len(a), len(b))


def fresh_key(queries, qid):
    q = queries[qid]
    return q["src"] if q["kind"] == "repeat" else qid


def root(queries, qid):
    """The original question a query asks (a paraphrase or repeat maps to its source)."""
    q = queries[qid]
    return q["src"] if q["kind"] != "unique" else qid


def score_replay(res, queries, fresh):
    n = len(res)
    exact = sum(1 for _, o, _ in res if o == "exact_hit")
    sem = sum(1 for _, o, _ in res if o == "semantic_hit")
    agrees = [agreement(fresh[fresh_key(queries, served)], fresh[fresh_key(queries, qid)])
              for qid, o, served in res if o != "miss"]
    sem_agrees = [agreement(fresh[fresh_key(queries, served)], fresh[fresh_key(queries, qid)])
                  for qid, o, served in res if o == "semantic_hit"]
    wrong = sum(1 for qid, o, served in res if o == "semantic_hit" and root(queries, served) != root(queries, qid))
    return dict(n=n, hit=(exact + sem) / n, exact=exact / n, sem=sem / n,
                agree=st.fmean(agrees) if agrees else float("nan"),
                sem_agree=st.fmean(sem_agrees) if sem_agrees else float("nan"),
                wrong_sem=wrong)


def synth_workload(queries, repeat_frac, seed):
    """All 30 unique questions asked once (random order) plus k re-asks, where
    k = round(30 * f / (1 - f)) so re-asks make up fraction f of the calls. A re-ask
    targets an already-asked question and is an exact repeat or, when one exists, a
    paraphrase (50/50)."""
    rng = random.Random(seed)
    uniques = [q["id"] for q in queries.values() if q["kind"] == "unique"]
    paras = defaultdict(list)
    for q in queries.values():
        if q["kind"] == "para":
            paras[q["src"]].append(q["id"])
    reps = {q["src"]: q["id"] for q in queries.values() if q["kind"] == "repeat"}
    order = uniques[:]
    rng.shuffle(order)
    k = round(len(uniques) * repeat_frac / (1 - repeat_frac))
    seq = order[:]
    for _ in range(k):
        pos = rng.randint(1, len(seq))
        asked = [x for x in seq[:pos] if queries[x]["kind"] == "unique"]
        src = rng.choice(asked)
        if paras[src] and rng.random() < 0.5:
            item = rng.choice(paras[src])
        else:
            item = reps.get(src, src)
        seq.insert(pos, item)
    return seq


# ── main ────────────────────────────────────────────────────────────────────

def main():
    queries = load_queries()
    have_all = all((OUT / f).exists() for f in ("embeddings.csv", "fresh.csv", "live_cache.csv"))
    emb = load_embeddings() if have_all else {}
    fresh = load_fresh() if have_all else {}
    workload = [l.strip() for l in (HERE / "workload.txt").read_text().splitlines() if l.strip()]
    device = (OUT / "device.txt").read_text()
    md = ["# On-device retrieval benchmark results", "", "```", device.strip(), "```", ""]

    # 1. per-stage latency (uncached)
    stages = list(csv.DictReader(open(OUT / "stages.csv")))
    cols = ["total_ms", "embed_query", "dense", "bm25", "fuse", "search_total", "scr",
            "cache_exact", "cache_semantic", "cache_put"]
    md += ["## 1. Per-stage latency of an uncached retrieval call", "",
           "| Stage | Mean ± SD (ms) | 95% CI | Median | p95 | n |", "|---|---|---|---|---|---|"]
    stage_summ = {}
    for c in cols:
        sm = summary([fnum(r[c]) for r in stages])
        stage_summ[c] = sm
        if sm:
            md.append(f"| {c} | {sm['mean']:.2f} ± {sm['sd']:.2f} | {sm['lo']:.2f}–{sm['hi']:.2f} | "
                      f"{sm['median']:.2f} | {sm['p95']:.2f} | {sm['n']} |")
    per_rep = defaultdict(list)
    for r in stages:
        per_rep[int(r["rep"])].append(float(r["total_ms"]))
    rep_means = [st.fmean(v) for _, v in sorted(per_rep.items())]
    temps = sorted({float(r["battery_temp_c"]) for r in stages})
    # SCR cost vs. the number of sentence windows it has to embed
    wpath = OUT / "windows.csv"
    if wpath.exists():
        win = {r["chunk_id"]: r for r in csv.DictReader(open(wpath))}
        xs_w, xs_c, ys = [], [], []
        for r in stages:
            ids = [c for c in r["chunk_ids"].split(";") if c]
            if r["scr"] and all(i in win for i in ids):
                xs_w.append(sum(int(win[i]["windows"]) for i in ids))
                xs_c.append(sum(int(win[i]["window_chars"]) for i in ids))
                ys.append(float(r["scr"]))

        def pearson(x, y):
            mx, my = st.fmean(x), st.fmean(y)
            sxy = sum((a - mx) * (b - my) for a, b in zip(x, y))
            sxx = sum((a - mx) ** 2 for a in x)
            syy = sum((b - my) ** 2 for b in y)
            return sxy / math.sqrt(sxx * syy), sxy / sxx, my - (sxy / sxx) * mx

        if len(ys) > 2:
            rw, bw, aw = pearson(xs_w, ys)
            rc, bc, ac = pearson(xs_c, ys)
            md += ["", "### SCR cost vs. window load", "",
                   f"Windows embedded per call: {fmt(summary(xs_w), 'windows', 1)}",
                   f"Window characters embedded per call: {fmt(summary(xs_c), 'chars', 0)}",
                   f"Pearson r(SCR ms, windows) = {rw:.3f}; slope {bw:.0f} ms per window, intercept {aw:.0f} ms",
                   f"Pearson r(SCR ms, window chars) = {rc:.3f}; slope {bc:.2f} ms per char, intercept {ac:.0f} ms",
                   "(Window counts computed host-side with the JDK BreakIterator, mirroring Sentences.kt; "
                   "Android's ICU-backed iterator may differ slightly.)"]

    md += ["", f"Per-repetition mean of total:{', '.join(f'{m:.1f}' for m in rep_means)} ms; "
               f"battery temperature range {temps[0]}–{temps[-1]} °C.",
           f"Outcomes in phase A: {dict((o, sum(1 for r in stages if r['outcome'] == o)) for o in {r['outcome'] for r in stages})}", ""]

    if not have_all:
        md.append("_Phases B/C not available yet — partial run._")
        (HERE / "results.md").write_text("\n".join(md) + "\n")
        print("\n".join(md))
        return 0

    # 2. live cache
    live = list(csv.DictReader(open(OUT / "live_cache.csv")))
    passes = sorted({int(r["pass"]) for r in live})
    md += ["## 2. Live cache, default configuration (capacity 32, τ = 0.96)", ""]
    by_out = defaultdict(list)
    for r in live:
        by_out[r["outcome"]].append(float(r["total_ms"]))
    rates = defaultdict(list)
    for p in passes:
        rows = [r for r in live if int(r["pass"]) == p]
        n = len(rows)
        e = sum(r["outcome"] == "exact_hit" for r in rows)
        s = sum(r["outcome"] == "semantic_hit" for r in rows)
        rates["hit"].append((e + s) / n)
        rates["exact"].append(e / n)
        rates["sem"].append(s / n)
    md.append(f"Workload: {len(workload)} retrieval calls per pass, {len(passes)} pass(es); "
              f"live run observed {len(live)} calls (stopped early for time).")
    md.append("")
    md.append("| Outcome | Calls / pass | Latency mean ± SD (ms) | 95% CI |")
    md.append("|---|---|---|---|")
    for o in ("miss", "semantic_hit", "exact_hit"):
        sm = summary(by_out.get(o, []))
        if sm:
            md.append(f"| {o} | {sm['n'] / len(passes):.1f} | {sm['mean']:.2f} ± {sm['sd']:.2f} | "
                      f"{sm['lo']:.2f}–{sm['hi']:.2f} |")
    miss = summary(by_out.get("miss", []))
    for o in ("semantic_hit", "exact_hit"):
        sm = summary(by_out.get(o, []))
        if sm and miss:
            md.append(f"\nSaving per {o} vs miss: {miss['mean'] - sm['mean']:.1f} ms "
                      f"({100 * (miss['mean'] - sm['mean']) / miss['mean']:.0f}% lower)")
    all_hits = by_out.get("semantic_hit", []) + by_out.get("exact_hit", [])
    if all_hits and miss:
        h = st.fmean(all_hits)
        md.append(f"\nSaving per hit (both kinds pooled) vs miss: {miss['mean'] - h:.1f} ms "
                  f"({100 * (miss['mean'] - h) / miss['mean']:.0f}% lower)")
    md.append(f"\nHit rate per pass: {st.fmean(rates['hit']) * 100:.1f}% "
              f"(exact {st.fmean(rates['exact']) * 100:.1f}%, semantic {st.fmean(rates['sem']) * 100:.1f}%); "
              f"identical across passes: {len(set(rates['hit'])) == 1}")

    # reuse agreement in the live run
    live_agree = []
    for r in live:
        if r["outcome"] in ("exact_hit", "semantic_hit"):
            got = [c for c in r["chunk_ids"].split(";") if c]
            live_agree.append(agreement(got, fresh[fresh_key(queries, r["qid"])]))
    if live_agree:
        md.append(f"\nReuse agreement@4 (served result vs fresh retrieval for the same query), live: "
                  f"{st.fmean(live_agree):.3f} over {len(live_agree)} hits")
    md.append("")

    # 3. replay validation + sweeps
    md += ["## 3. Trace-driven cache replay", ""]
    rep = replay(workload, queries, emb, fresh, 32, 0.96)
    pass1 = [r["outcome"] for r in live if int(r["pass"]) == passes[0]]
    sim = [o for _, o, _ in rep]
    match = sum(a == b for a, b in zip(pass1, sim))
    md.append(f"Validation at (32, 0.96): replay matches the live cache on {match}/{len(pass1)} observed calls "
              f"(live pass stopped after {len(pass1)} of {len(sim)} steps).")
    if match != len(pass1):
        md.append("**Replay does not reproduce the live cache exactly — sweep results below are NOT valid.**")
        for i, (a, b) in enumerate(zip(pass1, sim)):
            if a != b:
                md.append(f"- step {i} {workload[i]}: live={a} replay={b}")
    md.append("")

    md += ["### 3a. Capacity (benchmark workload, τ = 0.96)", "",
           "| Capacity | Hit rate | Exact | Semantic | Agreement@4 of reused results |", "|---|---|---|---|---|"]
    for cap in (2, 4, 8, 16, 32, 64):
        s = score_replay(replay(workload, queries, emb, fresh, cap, 0.96), queries, fresh)
        md.append(f"| {cap} | {s['hit'] * 100:.1f}% | {s['exact'] * 100:.1f}% | {s['sem'] * 100:.1f}% | {s['agree']:.3f} |")

    md += ["", "### 3b. Similarity threshold (benchmark workload, capacity 32)", "",
           "| τ | Hit rate | Exact | Semantic | Agreement@4 (all hits) | Agreement@4 (semantic hits) | Semantic hits on a different question |",
           "|---|---|---|---|---|---|---|"]
    for tau in (0.70, 0.75, 0.80, 0.85, 0.90, 0.93, 0.96, 0.98):
        s = score_replay(replay(workload, queries, emb, fresh, 32, tau), queries, fresh)
        sa = "—" if math.isnan(s["sem_agree"]) else f"{s['sem_agree']:.3f}"
        md.append(f"| {tau:.2f} | {s['hit'] * 100:.1f}% | {s['exact'] * 100:.1f}% | {s['sem'] * 100:.1f}% | "
                  f"{s['agree']:.3f} | {sa} | {s['wrong_sem']} |")

    md += ["", "### 3c. Query-repetition pattern (capacity 32, τ = 0.96; 30 unique questions + re-asks, 20 seeds each)", "",
           "| Re-asked share | Hit rate mean ± SD | Exact | Semantic | Agreement@4 |", "|---|---|---|---|---|"]
    for frac, label in ((0.1, "low (10%)"), (0.3, "medium (30%)"), (0.5, "high (50%)")):
        hits, ex, se, ag = [], [], [], []
        for seed in range(20):
            seq = synth_workload(queries, frac, seed)
            s = score_replay(replay(seq, queries, emb, fresh, 32, 0.96), queries, fresh)
            hits.append(s["hit"]); ex.append(s["exact"]); se.append(s["sem"]); ag.append(s["agree"])
        md.append(f"| {label}, {len(seq)} calls | {st.fmean(hits) * 100:.1f}% ± {st.stdev(hits) * 100:.1f} | "
                  f"{st.fmean(ex) * 100:.1f}% | {st.fmean(se) * 100:.1f}% | {st.fmean(ag):.3f} |")

    # paraphrase similarity distribution (explains the threshold behaviour)
    md += ["", "### 3d. Cosine similarity of paraphrase pairs vs. unrelated pairs", ""]
    para_s = [dot(emb[q["id"]], emb[q["src"]]) for q in queries.values() if q["kind"] == "para"]
    uniq = [q["id"] for q in queries.values() if q["kind"] == "unique"]
    unrel = [dot(emb[a], emb[b]) for i, a in enumerate(uniq) for b in uniq[i + 1:]]
    md.append(f"Paraphrase pairs: {fmt(summary(para_s), '', 3)}; min {min(para_s):.3f}, max {max(para_s):.3f}")
    md.append(f"Unrelated question pairs: {fmt(summary(unrel), '', 3)}; max {max(unrel):.3f}")
    md.append("")
    (HERE / "results.md").write_text("\n".join(md) + "\n")
    print("\n".join(md))


if __name__ == "__main__":
    sys.exit(main())
