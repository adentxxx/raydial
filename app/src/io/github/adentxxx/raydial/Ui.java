package io.github.adentxxx.raydial;
import java.util.*;
/** All screen logic. Does not depend on Android, so it can be tested on any computer. */
class Ui {
  interface Host { void launch(Item i); void info(Item i); void settings(); void save(); void sound(int s); }
  static final int S_MOVE = 0, S_OK = 1, S_BACK = 2, S_MENU = 3;
  static final int SIDE = 3;           // icons visible on each side
  final Host host;
  List<Item> main = new ArrayList<>(), more = new ArrayList<>();
  boolean inMore, moving;
  int target; float pos; int mainTarget;
  float page = 1, enter = 0, press = 0, menuA = 0, menuY = 0, vel = 0, moveA = 0;
  boolean pressed, sounds = true;
  final Glow glow = new Glow();
  private List<Integer> menuShown = new ArrayList<>();
  String time = "", date = "";
  List<Integer> menu; int menuSel;
  private long last;

  final Rays rays = new Rays();
  boolean gl;                          // the GPU draws the background, so the UI is not redrawn while idle
  private void fx(int s) { fx(s, 0); }
  private void fx(int s, int dir) { host.sound(s); rays.kick(s, dir); }

  Ui(Host h) { host = h; }
  List<Item> list() { return inMore ? more : main; }
  static int mod(int a, int n) { return ((a % n) + n) % n; }
  Item cur() { List<Item> l = list(); return l.isEmpty() ? null : l.get(mod(target, l.size())); }

  /** New app lists; the selected icon stays selected. */
  void setLists(List<Item> m, List<Item> o) {
    Item c = cur(); main = m; more = o;
    if (inMore && more.isEmpty()) { inMore = false; target = mainTarget; c = null; }
    if (c != null) select(c.id); else pos = target;
  }
  private void select(String id) {
    List<Item> l = list();
    for (int i = 0; i < l.size(); i++) if (l.get(i).id.equals(id)) { target = i; pos = i; return; }
    if (!l.isEmpty()) target = mod(target, l.size());
    pos = target;
  }

  void step(int d) {
    List<Item> l = list(); int n = l.size();
    if (menu != null || n < 2) return;
    if (moving) { Collections.swap(l, mod(target, n), mod(target + d, n)); pos += d; }
    target += d; fx(S_MOVE, d);
  }
  void vertical(int d) { if (menu != null) { menuSel = mod(menuSel + d, menu.size()); fx(S_MOVE); } }

  void ok() {
    Item c = cur(); if (c == null) return;
    fx(S_OK);
    if (moving) { moving = false; host.save(); return; }
    if (menu != null) { int m = menu.get(menuSel); menu = null; choose(m, c); return; }
    if (c.kind == Item.MORE) { if (!more.isEmpty()) { mainTarget = target; go(true); } }
    else if (c.kind == Item.SETTINGS) host.settings();
    else host.launch(c);
  }
  /** Menu labels. English by default, Main replaces them with translated resources. */
  static final int MOVE = 0, HIDE = 1, PIN = 2, INFO = 3, MUTE = 4, UNMUTE = 5;
  static final String[] LABELS = {"Move", "Move to More", "Add to home screen", "App info and uninstall", "Turn sounds off", "Turn sounds on"};
  String[] labels = LABELS.clone();
  void openMenu() {
    Item c = cur(); if (c == null || moving || menu != null) return;
    List<Integer> m = new ArrayList<>();
    if (inMore) m.add(PIN); else m.add(MOVE);
    if (c.kind == Item.APP) { if (!inMore) m.add(HIDE); m.add(INFO); }
    if (c.kind == Item.SETTINGS) m.add(sounds ? MUTE : UNMUTE);
    menu = menuShown = m; menuSel = 0; menuY = 0; pressed = false; fx(S_MENU);
  }
  private void choose(int m, Item c) {
    if (m == MOVE) moving = true;
    else if (m == MUTE || m == UNMUTE) { sounds = m == UNMUTE; host.save(); }
    else if (m == INFO) host.info(c);
    else if (m == HIDE) { main.remove(c); more.add(c); sort(more); target = mod(target, main.size()); pos = target; host.save(); }
    else if (m == PIN) {
      more.remove(c); int at = 0;
      while (at < main.size() && main.get(at).kind == Item.APP) at++;
      main.add(at, c); go(false); target = at; pos = at; host.save();
    }
  }
  static void sort(List<Item> l) {
    Collections.sort(l, new Comparator<Item>() { public int compare(Item a, Item b) { return a.label.compareToIgnoreCase(b.label); } });
  }
  private void go(boolean toMore) { inMore = toMore; target = toMore ? 0 : mainTarget; pos = target; page = 0; }
  void back() {
    if (moving || menu != null || inMore) fx(S_BACK);
    if (moving) { moving = false; host.save(); }
    else if (menu != null) menu = null;
    else if (inMore) go(false);
  }
  void home() {
    if (moving) { moving = false; host.save(); }
    menu = null; if (inMore) go(false);
  }

  /** The screen is shown again: icons float in softly. */
  void show() { rays.intro(); enter = 0; last = 0; pressed = false; press = 0; }
  void pause() { last = 0; }

  private static float to(float v, float goal, float dt, float speed) {
    v += (goal - v) * (1 - (float) Math.exp(-dt * speed)); return Math.abs(goal - v) < .002f ? goal : v;
  }
  /** One animation step. true: something moves and every frame is needed; false: only the background moves. */
  boolean tick(long ms) {
    float dt = last == 0 ? 0.016f : Math.min(0.05f, Math.max(0, ms - last) / 1000f);
    last = ms;
    float w = 13, x = pos - target, e = (float) Math.exp(-w * dt), q = (vel + w * x) * dt;   // critically damped spring
    pos = target + (x + q) * e; vel = (vel - w * q) * e;
    if (Math.abs(target - pos) < .002f && Math.abs(vel) < .02f) { pos = target; vel = 0; }
    page = Math.min(1, page + dt * 2.8f); enter = Math.min(1, enter + dt * 1.25f);
    press = to(press, pressed ? 1 : 0, dt, pressed ? 28 : 12);
    menuA = to(menuA, menu != null ? 1 : 0, dt, 15); menuY = to(menuY, menuSel, dt, 20); moveA = to(moveA, moving ? 1 : 0, dt, 14);
    Item c = cur(); if (c != null) glow.step(dt, Math.abs(vel), c.pal);
    boolean run = pos != target || page < 1 || enter < 1 || press != (pressed ? 1 : 0) || menuA != (menu != null ? 1 : 0)
        || (menu != null && menuY != menuSel) || moveA != (moving ? 1 : 0);
    if (!run && gl) last = 0;
    return run;
  }

  static int a(int rgb, float alpha) { return (Math.round(255 * Math.max(0, Math.min(1, alpha))) << 24) | (rgb & 0xffffff); }
  static float out(float v) { v = 1 - Math.max(0, Math.min(1, v)); return 1 - v * v * v; }
  static float mix(float a, float b, float t) { return a + (b - a) * t; }

  static final float ICON = 300, CY = 690, R = 1200, STEP = 22.5f;   // icon size, height of the active icon, wheel radius, step in degrees
  private final int[] ord = new int[16];

  void draw(Painter p) {
    float in = out(enter * 1.6f), dim = 1 - .82f * menuA;
    p.text(time, 960, 350 - 26 * (1 - in), 300, 0, a(0xffffff, in * dim));
    p.text(date, 960, 440 - 16 * (1 - in), 40, 1, a(0xffffff, .82f * in * (1 - menuA)));
    List<Item> l = list(); int n = l.size();
    if (n > 0) {
      int h = Math.min(SIDE, (n - 1) / 2), cnt = 0;
      for (int k = (int) Math.floor(pos - h - 1); k <= (int) Math.ceil(pos + h + 1); k++) {
        if (Math.abs(k - pos) >= h + 1) continue;
        int i = cnt++; while (i > 0 && Math.abs(ord[i - 1] - pos) < Math.abs(k - pos)) { ord[i] = ord[i - 1]; i--; }
        ord[i] = k;                                        // far icons are drawn first
      }
      for (int i = 0; i < cnt; i++) card(p, l.get(mod(ord[i], n)), ord[i] - pos, h, dim);
    }
    if (menuA > 0) drawMenu(p, cur());
  }
  private void card(Painter p, Item it, float d, int h, float dim) {
    float ad = Math.abs(d), near = Math.max(0, 1 - ad); near = near * near * (3 - 2 * near);
    float al = Math.min(1, h + 1 - ad) * dim * out(page) * mix(.42f, 1, near);   // inactive icons are dimmed
    float e = out(enter * 1.9f - .16f * ad - .1f); al *= e; if (al <= .004f) return;
    float s = ICON * mix(.66f, 1, near) * (1 - .07f * press * near) * (1 + .04f * moveA * near);
    double an = Math.toRadians(STEP * d);                 // icons travel along the circle but stay upright
    float cx = 960 + R * (float) Math.sin(an), cy = CY + R * (1 - (float) Math.cos(an)) + 90 * (1 - e) + 46 * (1 - out(page));
    if (cy - s / 2 > 1080) return;
    if (it.img != null) p.image(it.img, cx, cy, s, al);
    else p.box(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2, s * .24f, a(0x23272e, al));   // still loading
    if (it.shown == null) fit(p, it);
    p.text(it.shown, cx, cy + s / 2 + mix(44, 66, near), it.shownSize * mix(.76f, 1, near), 2, a(0xffffff, al * mix(1.55f, 1, near)));
    if (moveA > 0 && near > 0) {
      p.text("‹", cx - 192, cy + 24, 76, 1, a(0xffffff, al * moveA * near)); p.text("›", cx + 192, cy + 24, 76, 1, a(0xffffff, al * moveA * near));
    }
  }
  private static void fit(Painter p, Item it) {
    float z = 38, max = 380; String s = it.label;
    while (z > 30 && p.width(s, z, 2) > max) z--;
    if (p.width(s, z, 2) > max) { while (s.length() > 1 && p.width(s + "…", z, 2) > max) s = s.substring(0, s.length() - 1); s = s.trim() + "…"; }
    it.shown = s; it.shownSize = z;
  }
  private void drawMenu(Painter p, Item c) {
    float m = menuA, rh = 96, hh = menuShown.size() * rh, w = 720, top = 560 - hh / 2 + 34 * (1 - m), l = 960 - w / 2;
    p.box(0, 0, 1920, 1080, 0, a(0, .38f * m));
    if (c != null) p.text(c.label, 960, top - 58, 50, 2, a(0xffffff, m));
    p.box(l - 16, top - 16, l + w + 16, top + hh + 16, 64, a(0x16181d, .74f * m));
    p.ring(l - 16, top - 16, l + w + 16, top + hh + 16, 64, 2, a(0xffffff, .20f * m));
    p.box(l, top + menuY * rh, l + w, top + menuY * rh + rh, 48, a(0xffffff, .96f * m));
    for (int i = 0; i < menuShown.size(); i++) {
      float s = Math.max(0, 1 - Math.abs(menuY - i)); int g = Math.round(mix(255, 18, s));
      p.text(labels[menuShown.get(i)], 960, top + i * rh + 61, 36, s > .5f ? 2 : 1, a(g << 16 | g << 8 | g, m));
    }
  }
}
