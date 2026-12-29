package io.github.adentxxx.raydial;
import java.util.*;
/** Chooses which apps appear on the wheel on the very first start. The rest goes to "More". */
class Defaults {
  static class App { final String id, label; final boolean tv, system; App(String id, String label, boolean tv, boolean system) { this.id = id; this.label = label; this.tv = tv; this.system = system; } }
  /** TV apps the user installed first, then preinstalled TV apps, then phone apps. Alphabetical inside each group. */
  private static int rank(App a) { return a.tv ? a.system ? 1 : 0 : a.system ? 3 : 2; }
  static List<String> pick(List<App> apps, int max) {
    List<App> l = new ArrayList<>(apps);
    Collections.sort(l, new Comparator<App>() { public int compare(App a, App b) { int d = rank(a) - rank(b); return d != 0 ? d : a.label.compareToIgnoreCase(b.label); } });
    List<String> r = new ArrayList<>(); for (App a : l) if (r.size() < max && rank(a) < 3) r.add(a.id); return r;
  }
}
