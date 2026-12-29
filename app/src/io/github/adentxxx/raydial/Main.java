package io.github.adentxxx.raydial;
import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.*;

public class Main extends Activity implements Ui.Host {
  static final int ICON = Squircle.N;
  static final String TAG = "Raydial"; static final int FIRST = 5;      // how many apps the wheel gets on the very first start
  static final Set<String> SKIP = new HashSet<>(Arrays.asList("com.android.tv.settings", "com.android.settings",
      "com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher", "com.google.android.tungsten.setupwraith"));
  final Ui ui = new Ui(this);
  final Handler handler = new Handler(Looper.getMainLooper());
  final Map<String, Object[]> icons = new HashMap<>();   // {icon, colours}; main thread only
  Screen view; FrameLayout root; RaysView rays; long beat; boolean odd; SharedPreferences prefs; volatile int generation; boolean visible;
  SoundPool pool; final int[] sfx = new int[4]; long lastMove;

  final BroadcastReceiver clock = new BroadcastReceiver() { public void onReceive(Context c, Intent i) { updateClock(); } };
  final BroadcastReceiver packages = new BroadcastReceiver() { public void onReceive(Context c, Intent i) {
    if (i.getData() != null) icons.remove(i.getData().getSchemeSpecificPart());
    load();
  } };

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    prefs = getSharedPreferences("home", 0); ui.sounds = prefs.getBoolean("sounds", true); ui.labels = getResources().getStringArray(R.array.menu);
    pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
    String[] names = {"s_move", "s_ok", "s_back", "s_menu"};
    for (int i = 0; i < 4; i++) sfx[i] = pool.load(this, getResources().getIdentifier(names[i], "raw", getPackageName()), 1);
    view = new Screen(this); root = new FrameLayout(this); startRays(); root.addView(view); setContentView(root); view.requestFocus();
    IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
    f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addAction(Intent.ACTION_PACKAGE_CHANGED); f.addDataScheme("package");
    registerReceiver(packages, f);
    load();
  }
  @Override protected void onDestroy() { unregisterReceiver(packages); pool.release(); super.onDestroy(); }
  @Override protected void onStart() {
    super.onStart();
    IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
    f.addAction(Intent.ACTION_TIME_CHANGED); f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
    registerReceiver(clock, f); visible = true; ui.show(); updateClock();
    if (rays != null) { rays.onResume(); beat = 0; Choreographer.getInstance().removeFrameCallback(loop); Choreographer.getInstance().postFrameCallback(loop); }
  }
  @Override protected void onStop() { visible = false; ui.pause(); if (rays != null) rays.onPause(); unregisterReceiver(clock); super.onStop(); }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); ui.home(); view.invalidate(); }

  void updateClock() {
    Date d = new Date(); Locale l = getResources().getConfiguration().locale;
    ui.time = new SimpleDateFormat(android.text.format.DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm", Locale.US).format(d);
    ui.date = new SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(l, "EEEEdMMMM"), l).format(d);
    view.invalidate();
  }

  /** Rays on the GPU. If starting them failed twice, the simple background stays until the next update: a home screen must always work. */
  void startRays() {
    int version = 0; try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; } catch (Exception e) { }
    final String key = "gl_tries_" + version; int tries = prefs.getInt(key, 0);
    int es = ((android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE)).getDeviceConfigurationInfo().reqGlEsVersion;
    if (tries >= 2 || es < 0x30000) { android.util.Log.w(TAG, "simple background, es " + Integer.toHexString(es) + ", failed starts " + tries); return; }
    prefs.edit().putInt(key, tries + 1).commit();
    rays = new RaysView(this, ui.rays, new RaysView.Listener() {
      public void works() { prefs.edit().putInt(key, 0).apply(); }
      public void failed(String why) {
        android.util.Log.e(TAG, "background failed: " + why); prefs.edit().putInt(key, 9).apply();
        if (rays != null) { root.removeView(rays); rays = null; ui.gl = false; view.invalidate(); }
      }
    });
    root.addView(rays); ui.gl = true;
  }
  final Choreographer.FrameCallback loop = new Choreographer.FrameCallback() { public void doFrame(long ns) {
    if (!visible || rays == null) return;
    float dt = beat == 0 ? .016f : Math.min(.05f, (ns - beat) / 1e9f); beat = ns;
    Item c = ui.cur(); if (c != null) ui.rays.step(dt, ui.vel, c.pal);
    odd = !odd; if (odd || ui.rays.busy()) rays.requestRender();      // 30 fps while idle, 60 in motion
    Choreographer.getInstance().postFrameCallback(this);
  } };

  /** Apps and icons are read in the background, the screen does not wait for them. */
  void load() {
    final int gen = ++generation; final Set<String> have = new HashSet<>(icons.keySet());
    final Item[] own = {new Item(Item.MORE, "#more", getString(R.string.more)), new Item(Item.SETTINGS, "#settings", getString(R.string.settings))};
    new Thread() { public void run() {
      final PackageManager pm = getPackageManager();
      final Set<String> skip = new HashSet<>(SKIP); skip.add(getPackageName());      // other home screens do not belong on the wheel
      for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) skip.add(r.activityInfo.packageName);
      final LinkedHashMap<String, ResolveInfo> found = new LinkedHashMap<>(); final Set<String> tv = new HashSet<>();
      for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER})
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
          String p = r.activityInfo.packageName;
          if (cat.equals(Intent.CATEGORY_LEANBACK_LAUNCHER)) tv.add(p);
          if (!skip.contains(p) && !found.containsKey(p)) found.put(p, r);
        }
      final List<Item> apps = new ArrayList<>();
      for (Map.Entry<String, ResolveInfo> e : found.entrySet())
        apps.add(new Item(Item.APP, e.getKey(), String.valueOf(e.getValue().loadLabel(pm))));
      if (prefs.getString("main", null) == null) {
        List<Defaults.App> l = new ArrayList<>();
        for (Item i : apps) l.add(new Defaults.App(i.id, i.label, tv.contains(i.id), (found.get(i.id).activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0));
        prefs.edit().putString("main", android.text.TextUtils.join(",", Defaults.pick(l, FIRST))).commit();
      }
      final List<String> first = Arrays.asList(prefs.getString("main", "").split(","));
      handler.post(new Runnable() { public void run() { if (gen == generation) arrange(apps, own); } });
      List<Item> all = new ArrayList<>(Arrays.asList(own)); all.addAll(apps);
      Collections.sort(all, new Comparator<Item>() {       // icons visible on the home screen come first
        int n(Item i) { int k = first.indexOf(i.id); return k >= 0 ? k : i.kind != Item.APP ? 3 : 999; }
        public int compare(Item a, Item b) { return Integer.compare(n(a), n(b)); }
      });
      for (final Item it : all) {
        if (have.contains(it.id)) continue;
        final Object[] r;
        try {
          if (gen != generation) return;
          Object[] q = it.kind == Item.APP ? icon(pm, found.get(it.id)) : own(it);
          int[] px = Squircle.cut((int[]) q[0]), pal = (int[]) q[1];
          Bitmap b = Bitmap.createBitmap(px, ICON, ICON, Bitmap.Config.ARGB_8888); b.setHasMipMap(true);
          r = new Object[]{b, pal};
        } catch (Throwable t) { continue; }
        handler.post(new Runnable() { public void run() { if (gen != generation) return; icons.put(it.id, r); dress(it); view.invalidate(); } });
      }
    } }.start();
  }
  void dress(Item i) {
    Object[] r = icons.get(i.id); if (r == null) return;
    i.img = r[0]; i.pal = (int[]) r[1];
  }
  void arrange(List<Item> apps, Item[] own) {
    Map<String, Item> by = new LinkedHashMap<>();
    for (Item i : apps) { dress(i); by.put(i.id, i); }
    for (Item i : own) { dress(i); by.put(i.id, i); }
    List<String> order = new ArrayList<>(Arrays.asList(prefs.getString("main", "").split(",")));
    for (String s : new String[]{"#more", "#settings"}) if (!order.contains(s)) order.add(s);
    List<Item> m = new ArrayList<>();
    for (String id : order) { Item i = by.remove(id); if (i != null) m.add(i); }
    List<Item> o = new ArrayList<>(by.values()); Ui.sort(o);
    ui.setLists(m, o); view.invalidate();
  }

  static int[] pixels(Bitmap b) { int[] px = new int[ICON * ICON]; b.getPixels(px, 0, ICON, 0, 0, ICON, ICON); return px; }
  /** "More" and "Settings": a white glyph on a flat colour. */
  Object[] own(Item it) throws Exception {
    Bitmap b = Bitmap.createBitmap(ICON, ICON, Bitmap.Config.ARGB_8888); b.eraseColor(0xff000000 | Squircle.dark(it.pal[0], .85f));
    java.io.InputStream in = getAssets().open(it.kind == Item.MORE ? "glyph/more.png" : "glyph/settings.png");
    int m = Math.round(ICON * .16f); Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
    new Canvas(b).drawBitmap(BitmapFactory.decodeStream(in), null, new Rect(m, m, ICON - m, ICON - m), p); in.close();
    return new Object[]{pixels(b), it.pal};
  }
  /** The app's own icon filling the whole square, and its colours. */
  static Object[] icon(PackageManager pm, ResolveInfo r) throws Exception {
    Drawable d = null; int res = r.getIconResource();
    if (res != 0) try {                          // the sharpest version of the icon
      d = pm.getResourcesForApplication(r.activityInfo.applicationInfo).getDrawableForDensity(res, 640, null);
    } catch (Exception e) { d = null; }
    if (d == null) d = r.loadIcon(pm);
    Bitmap b = Bitmap.createBitmap(ICON, ICON, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b);
    if (d.getClass().getName().equals("android.graphics.drawable.AdaptiveIconDrawable")) {
      int o = ICON / 4;                          // adaptive icon layers are 1.5 times larger than the visible part
      b.eraseColor(0xff000000);
      for (String g : new String[]{"getBackground", "getForeground"}) {
        Drawable layer = (Drawable) d.getClass().getMethod(g).invoke(d);
        if (layer != null) { layer.setBounds(-o, -o, ICON + o, ICON + o); layer.draw(c); }
      }
      int[] px = pixels(b); return new Object[]{px, Glow.palette(px)};
    }
    d.setBounds(0, 0, ICON, ICON); d.draw(c);
    int[] px = pixels(b), pal = Glow.palette(px); int q = 7, z = ICON - 8;
    boolean full = Color.alpha(b.getPixel(q, q)) > 250 && Color.alpha(b.getPixel(z, q)) > 250
        && Color.alpha(b.getPixel(q, z)) > 250 && Color.alpha(b.getPixel(z, z)) > 250;
    if (!full) {                                 // transparent corners: the icon goes on a dark tile of its own colour
      b.eraseColor(0xff000000 | Squircle.dark(pal[0], .28f)); int in = Math.round(ICON * .14f);
      d.setBounds(in, in, ICON - in, ICON - in); d.draw(c); px = pixels(b);
    }
    return new Object[]{px, pal};
  }

  public void launch(Item i) {
    PackageManager pm = getPackageManager();
    Intent t = pm.getLeanbackLaunchIntentForPackage(i.id);
    if (t == null) t = pm.getLaunchIntentForPackage(i.id);
    open(t);
  }
  public void info(Item i) { open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + i.id))); }
  public void settings() { open(new Intent(Settings.ACTION_SETTINGS)); }
  void open(Intent t) {
    try { t.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      float k = view.getWidth() / 1920f; int w = Math.round(Ui.ICON * k), h = w;   // the app grows out of its icon
      startActivity(t, android.app.ActivityOptions.makeScaleUpAnimation(view, (view.getWidth() - w) / 2, Math.round(Ui.CY * k) - h / 2, w, h).toBundle());
    }
    catch (Exception e) { Toast.makeText(this, R.string.cannot_open, Toast.LENGTH_SHORT).show(); }
  }
  public void save() {
    StringBuilder s = new StringBuilder();
    for (Item i : ui.main) { if (s.length() > 0) s.append(','); s.append(i.id); }
    prefs.edit().putString("main", s.toString()).putBoolean("sounds", ui.sounds).apply();
  }
  public void sound(int s) {
    if (!ui.sounds) return;
    float v = 1;
    if (s == Ui.S_MOVE) {                        // quieter and rarer clicks while a key is held
      long now = SystemClock.uptimeMillis(), gap = now - lastMove; if (gap < 85) return;
      lastMove = now; if (gap < 200) v = .6f;
    }
    pool.play(sfx[s], v, v, 1, 0, 1);
  }

  static boolean isOk(int k) { return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_BUTTON_A; }
  @Override public boolean onKeyDown(int k, KeyEvent e) {
    if (isOk(k)) { if (e.getRepeatCount() == 0) { ui.pressed = ui.menu == null; view.invalidate(); } e.startTracking(); return true; }
    switch (k) {
      case KeyEvent.KEYCODE_DPAD_LEFT: ui.step(-1); break;
      case KeyEvent.KEYCODE_DPAD_RIGHT: ui.step(1); break;
      case KeyEvent.KEYCODE_DPAD_UP: ui.vertical(-1); break;
      case KeyEvent.KEYCODE_DPAD_DOWN: ui.vertical(1); break;
      case KeyEvent.KEYCODE_MENU: ui.openMenu(); break;
      case KeyEvent.KEYCODE_BACK: if (e.getRepeatCount() == 0) ui.back(); break;
      default: return super.onKeyDown(k, e);
    }
    view.invalidate(); return true;
  }
  @Override public boolean onKeyLongPress(int k, KeyEvent e) {
    if (!isOk(k)) return super.onKeyLongPress(k, e);
    ui.openMenu(); view.invalidate(); return true;
  }
  @Override public boolean onKeyUp(int k, KeyEvent e) {
    if (isOk(k)) { ui.pressed = false; view.invalidate(); if (e.isTracking() && !e.isCanceled()) { ui.ok(); view.invalidate(); } return true; }
    return k == KeyEvent.KEYCODE_BACK || super.onKeyUp(k, e);
  }

  class Screen extends View implements Painter {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), grain = new Paint();
    final Paint[] fonts = new Paint[3]; final RectF rect = new RectF(); Canvas c;
    final Bitmap[] back = new Bitmap[2]; int flip;
    Screen(Context x) {
      super(x); setFocusable(true); setFocusableInTouchMode(true); setDefaultFocusHighlightEnabled0();
      String[] f = {"clock.ttf", "text.ttf", "bold.ttf"};
      for (int i = 0; i < 3; i++) {
        fonts[i] = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        fonts[i].setTypeface(Typeface.createFromAsset(x.getAssets(), f[i])); fonts[i].setTextAlign(Paint.Align.CENTER);
      }
      for (int i = 0; i < 2; i++) back[i] = Bitmap.createBitmap(Glow.W, Glow.H, Bitmap.Config.ARGB_8888);
      line.setStyle(Paint.Style.STROKE);
      int g = 128; int[] px = new int[g * g]; Random r = new Random(7);      // light grain against gradient banding
      for (int i = 0; i < px.length; i++) px[i] = r.nextInt(6) << 24 | (r.nextBoolean() ? 0xffffff : 0);
      grain.setShader(new BitmapShader(Bitmap.createBitmap(px, g, g, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
    }
    void setDefaultFocusHighlightEnabled0() {
      try { View.class.getMethod("setDefaultFocusHighlightEnabled", boolean.class).invoke(this, false); } catch (Exception e) { }
    }
    @Override protected void onDraw(Canvas canvas) {
      boolean run = ui.tick(SystemClock.uptimeMillis());
      c = canvas;
      if (!ui.gl) {
      ui.glow.render(); flip ^= 1; back[flip].setPixels(ui.glow.px, 0, Glow.W, 0, 0, Glow.W, Glow.H);
      paint.setColor(0xff000000); rect.set(-12, -12, getWidth() + 12, getHeight() + 12); c.drawBitmap(back[flip], null, rect, paint);
      c.drawRect(0, 0, getWidth(), getHeight(), grain);
      }
      c.save();
      float s = Math.min(getWidth() / 1920f, getHeight() / 1080f);
      c.translate((getWidth() - 1920 * s) / 2, (getHeight() - 1080 * s) / 2); c.scale(s, s);
      ui.draw(this); c.restore();
      if (!visible) return;                       // nothing is drawn behind an open app
      if (run) postInvalidateOnAnimation(); else if (!ui.gl) postInvalidateDelayed(30);
    }
    public void box(float l, float t, float r, float b, float rad, int argb) {
      paint.setColor(argb); rect.set(l, t, r, b); c.drawRoundRect(rect, rad, rad, paint);
    }
    public void ring(float l, float t, float r, float b, float rad, float w, int argb) {
      line.setStrokeWidth(w); line.setColor(argb); rect.set(l, t, r, b); c.drawRoundRect(rect, rad, rad, line);
    }
    public void text(String s, float cx, float y, float size, int w, int argb) {
      fonts[w].setTextSize(size); fonts[w].setColor(argb); c.drawText(s, cx, y, fonts[w]);
    }
    public float width(String s, float size, int w) { fonts[w].setTextSize(size); return fonts[w].measureText(s); }
    public void image(Object img, float cx, float cy, float s, float al) {
      paint.setColor(0xff000000); paint.setAlpha(Math.round(255 * al));
      rect.set(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2); c.drawBitmap((Bitmap) img, null, rect, paint);
    }
  }
}
