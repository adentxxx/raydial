package io.github.adentxxx.raydial;
import java.util.*;

/** Logic tests. No Android and no test framework: build.sh runs main(). */
public class UiTest {
  static final List<String> log = new ArrayList<>();
  static long clock = 1000;

  static void is(Object got, Object want) { if (!Objects.equals(got, want)) throw new AssertionError("got " + got + ", want " + want); }
  static Item app(String name) { return new Item(Item.APP, name, name); }
  /** Lets every animation finish. Fails if the screen never comes to rest. */
  static void settle(Ui u) { int n = 0; while (u.tick(clock += 16)) if (++n > 250) throw new AssertionError("animation never settles"); }
  static final Painter BLANK = new Painter() {
    public void box(float l, float t, float r, float b, float rad, int argb) { check(l, t, r, b, rad); }
    public void ring(float l, float t, float r, float b, float rad, float w, int argb) { check(l, t, r, b, rad); }
    public void text(String s, float x, float y, float size, int w, int argb) { if (s == null) throw new AssertionError("null text"); check(x, y, size); }
    public float width(String s, float size, int w) { return s.length() * size * .55f; }
    public void image(Object i, float x, float y, float s, float a) { check(x, y, s, a); }
    void check(float... v) { for (float x : v) if (Float.isNaN(x) || Float.isInfinite(x)) throw new AssertionError("bad coordinate"); }
  };
  static Ui make() {
    Ui u = new Ui(new Ui.Host() {
      public void launch(Item i) { log.add("launch " + i.id); }
      public void info(Item i) { log.add("info " + i.id); }
      public void settings() { log.add("settings"); }
      public void save() { log.add("save"); }
      public void sound(int s) { }
    });
    u.gl = true; u.time = "15:24"; u.date = "Sunday, 27 December"; return u;
  }
  static void fill(Ui u) {
    List<Item> main = new ArrayList<>(Arrays.asList(app("Video"), app("Movies"), app("Music"), new Item(Item.MORE, "#more", "More"), new Item(Item.SETTINGS, "#settings", "Settings")));
    u.setLists(main, new ArrayList<>(Arrays.asList(app("Browser"), app("Files with a very very long name that does not fit"))));
  }
  static void find(Ui u, int kind) { for (int i = 0; u.cur().kind != kind; i++) { if (i > 50) throw new AssertionError("not found"); u.step(1); } }
  static String last() { return log.get(log.size() - 1); }

  static void navigation() {
    Ui u = make(); u.ok(); u.step(1); u.openMenu(); u.tick(1); u.draw(BLANK);              // an empty list must not crash
    fill(u); u.show(); settle(u); u.draw(BLANK);
    u.step(1); settle(u); u.ok(); is(last(), "launch Movies");
    for (int i = 0; i < 44; i++) { u.step(-1); u.tick(clock += 16); u.draw(BLANK); }       // the wheel is endless in both directions
    settle(u); is(u.cur().id, "Music");
    find(u, Item.SETTINGS); u.ok(); is(last(), "settings");
  }
  static void editing() {
    Ui u = make(); fill(u); u.step(1);
    u.openMenu(); is(u.menu.get(0), Ui.MOVE); u.ok(); is(u.moving, true); u.step(1); u.ok(); is(u.main.get(2).id, "Movies"); is(u.cur().id, "Movies"); is(last(), "save");
    u.openMenu(); u.vertical(1); u.ok(); is(u.main.size(), 4); is(u.more.size(), 3);        // moved to "More"
    find(u, Item.MORE); u.ok(); is(u.inMore, true); settle(u); u.draw(BLANK);
    while (!u.cur().id.equals("Movies")) u.step(1);
    u.openMenu(); is(u.menu.get(0), Ui.PIN); settle(u); u.draw(BLANK); u.ok(); is(u.inMore, false); is(u.cur().id, "Movies"); is(u.main.size(), 5);
    find(u, Item.MORE); u.ok(); u.back(); is(u.inMore, false); is(u.cur().kind, Item.MORE); u.ok(); u.home(); is(u.inMore, false);
    find(u, Item.SETTINGS); u.openMenu(); u.vertical(1); u.ok(); is(u.sounds, false); u.openMenu(); is(u.menu.get(1), Ui.UNMUTE); u.back(); is(u.menu, null);
    is(u.labels.length, 6);
  }
  static void defaults() {
    List<Defaults.App> l = Arrays.asList(new Defaults.App("sys.tv", "Alpha", true, true), new Defaults.App("sys.phone", "Beta", false, true), new Defaults.App("my.phone", "Gamma", false, false), new Defaults.App("my.tv2", "Zeta", true, false), new Defaults.App("my.tv1", "delta", true, false));
    is(Defaults.pick(l, 5), Arrays.asList("my.tv1", "my.tv2", "sys.tv", "my.phone")); is(Defaults.pick(l, 2), Arrays.asList("my.tv1", "my.tv2")); is(Defaults.pick(new ArrayList<Defaults.App>(), 5).size(), 0);
  }
  static double lum(int c) { double[] w = {.2126, .7152, .0722}; double s = 0; for (int i = 0; i < 3; i++) { double v = (c >> (16 - 8 * i) & 255) / 255.; s += w[i] * (v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4)); } return s; }
  /** White clock on the fallback background: at least 4.5:1 for every hue. */
  static void contrast() {
    double worst = 99;
    for (int h = 0; h < 24; h++) {
      Glow g = new Glow(); int c = 0xff000000 | Glow.hsv(h / 4f, .8f, .92f); int[] pal = Glow.palette(new int[]{c, c});
      for (int t = 0; t < 60; t++) { g.step(.4f, 0, pal); g.render(); for (int y = 5; y < 20; y++) for (int x = 22; x < 74; x++) worst = Math.min(worst, 1.05 / (lum(g.px[y * Glow.W + x]) + .05)); }
    }
    if (worst < 4.5) throw new AssertionError("clock contrast " + worst);
  }
  static void rays() {
    Rays r = new Rays(); for (int i = 0; i < 50; i++) { r.kick(i % 4, 1); r.step(.2f, 99, new int[]{0, 0xffffff, 0xff}); }
    float[] f = new float[Rays.SIZE]; r.read(f); for (float v : f) if (Float.isNaN(v)) throw new AssertionError("NaN in background state");
    for (int i = 0; i < 30; i++) r.step(.1f, 0, new int[]{1, 2, 3}); is(r.busy(), false);
  }
  public static void main(String[] a) { navigation(); editing(); defaults(); contrast(); rays(); System.out.println("tests ok"); }
}
