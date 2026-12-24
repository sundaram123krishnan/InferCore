#!/usr/bin/env python3
"""Analyse the on-device retrieval-gate (C1) evaluation: out/gate.csv -> gate_results.md."""
import csv
import math
import statistics as st
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE / "out"


def wilson(k, n, z=1.96):
    if n == 0:
        return float("nan"), float("nan")
    p = k / n
    den = 1 + z * z / n
    centre = (p + z * z / (2 * n)) / den
    half = z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / den
    return centre - half, centre + half


def pct(k, n):
    lo, hi = wilson(k, n)
    return f"{100 * k / n:.1f}% ({k}/{n}; 95% CI {100 * lo:.1f}–{100 * hi:.1f}%)" if n else "—"


def summ(xs):
    xs = [x for x in xs if x is not None and x >= 0]
    if not xs:
        return "—"
    s = sorted(xs)
    sd = st.stdev(xs) if len(xs) > 1 else 0.0
    return (f"{st.fmean(xs) / 1000:.1f} ± {sd / 1000:.1f} s (median {st.median(s) / 1000:.1f} s, "
            f"max {s[-1] / 1000:.1f} s, n={len(xs)})")


def main():
    import sys
    name = sys.argv[1] if len(sys.argv) > 1 else "gate.csv"
    allrows = list(csv.DictReader(open(OUT / name)))
    controls = [r for r in allrows if r["subtype"].startswith("control")]
    rows = [r for r in allrows if not r["subtype"].startswith("control")]
    cfg = (OUT / "gate_config.txt").read_text().strip()
    called = lambda r: r["decision"] == "search_documents"
    pos = [r for r in rows if r["label"] == "doc"]
    neg = [r for r in rows if r["label"] == "general"]
    tp = sum(called(r) for r in pos)
    fn = len(pos) - tp
    fp = sum(called(r) for r in neg)
    tn = len(neg) - fp
    n = len(rows)
    md = ["# Retrieval-gate (C1) evaluation", "", "```", cfg, "```", ""]
    if controls:
        md += ["## Positive controls (explicit tool requests)", "", "| id | Expected | Decision | Answer (first 160 chars) |", "|---|---|---|---|"]
        for r in controls:
            exp = "search_documents" if r["label"] == "doc" else "device tool"
            md.append(f"| {r['qid']} | {exp} | {r['decision']} {r['tool']} | {r.get('content', '')[:160]} |")
        md.append("")
    md += ["## Labelled queries", ""]
    md += ["| | Called search_documents | Did not call |", "|---|---|---|",
           f"| Needs documents (n={len(pos)}) | {tp} (TP) | {fn} (FN) |",
           f"| General (n={len(neg)}) | {fp} (FP) | {tn} (TN) |", ""]
    md.append(f"- Precision: {pct(tp, tp + fp)}")
    md.append(f"- Recall: {pct(tp, len(pos))}")
    md.append(f"- Specificity (general queries correctly not retrieved): {pct(tn, len(neg))}")
    md.append(f"- Accuracy: {pct(tp + tn, n)}")
    md.append(f"- Retrieval skip rate over the whole set: {pct(n - tp - fp, n)}")
    if tp + fp and tp:
        prec, rec = tp / (tp + fp), tp / len(pos)
        md.append(f"- F1: {2 * prec * rec / (prec + rec):.3f}")
    md.append("")
    hard = [r for r in neg if r["subtype"] == "hard_negative"]
    easy = [r for r in neg if r["subtype"] == "general"]
    md.append(f"- False retrievals on hard negatives (general questions on document topics): "
              f"{pct(sum(called(r) for r in hard), len(hard))}")
    md.append(f"- False retrievals on everyday general queries: {pct(sum(called(r) for r in easy), len(easy))}")
    decisions = {}
    for r in rows:
        decisions[r["decision"]] = decisions.get(r["decision"], 0) + 1
    md.append(f"- Decision outcomes: {decisions}")
    other = [f"{r['qid']}→{r['tool']}" for r in rows if r["decision"] == "other_tool"]
    if other:
        md.append(f"- Calls to a different tool: {', '.join(other)}")
    resets = {}
    for r in rows:
        resets[r["reset"]] = resets.get(r["reset"], 0) + 1
    md.append(f"- Conversation reset per query: {resets}")
    md.append("")
    f = lambda v: float(v) if v not in ("", None) else None
    md.append(f"- Time to tool call (TP+FP): {summ([f(r['decision_ms']) for r in rows if called(r)])}")
    md.append(f"- Time to first answer token on turns that skipped retrieval: "
              f"{summ([f(r['first_content_ms']) for r in rows if r['decision'] == 'no_tool'])}")
    md.append(f"- Conversation reset time (reload or snapshot, see reset column): {summ([f(r['reset_ms']) for r in rows])}")
    md.append("")
    md.append("Missed document queries (FN): " + ", ".join(r["qid"] for r in pos if not called(r)))
    md.append("")
    md.append("False retrievals (FP): " + ", ".join(r["qid"] for r in neg if called(r)))
    (HERE / (name.replace(".csv", "") + "_results.md")).write_text("\n".join(md) + "\n")
    print("\n".join(md))


if __name__ == "__main__":
    main()
