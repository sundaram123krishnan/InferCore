import java.nio.file.*; import java.text.BreakIterator; import java.util.*;
/** Mirrors Sentences.kt + SentenceWindowRefiner.buildWindows (size 3, overlap 2 -> step 1). */
public class Windows {
  public static void main(String[] a) throws Exception {
    System.out.println("chunk_id,chars,sentences,windows,window_chars");
    for (String line : Files.readAllLines(Paths.get(a[0]))) {
      String[] parts = line.split("\t", 2);
      String text = new String(Base64.getDecoder().decode(parts[1]), "UTF-8");
      List<int[]> s = spans(text); int n = s.size(); int windows = 0; long wchars = 0;
      if (n == 0) { windows = 1; wchars = text.length(); }
      for (int start = 0; start < n; start++) {
        int end = Math.min(start + 3, n); windows++; wchars += s.get(end - 1)[1] - s.get(start)[0];
        if (end >= n) break;
      }
      System.out.println(parts[0] + "," + text.length() + "," + n + "," + windows + "," + wchars);
    }
  }
  static List<int[]> spans(String t) {
    List<int[]> out = new ArrayList<>(); if (t.isBlank()) return out;
    BreakIterator it = BreakIterator.getSentenceInstance(Locale.ROOT); it.setText(t);
    int st = it.first(), en = it.next();
    while (en != BreakIterator.DONE) { if (!t.substring(st, en).isBlank()) out.add(new int[]{st, en}); st = en; en = it.next(); }
    return out;
  }
}
