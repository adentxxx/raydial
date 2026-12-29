package io.github.adentxxx.raydial;
import android.content.Context;
import android.opengl.*;
import android.os.*;
import android.util.Log;
import java.io.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Ray background on OpenGL ES 3. Runs on its own thread below the UI. */
class RaysView extends GLSurfaceView implements GLSurfaceView.Renderer {
  interface Listener { void failed(String why); void works(); }
  private static final int[][] LEVEL = {{1280, 720, 7000}, {960, 540, 4500}, {854, 480, 2200}};
  private final Rays rays; private final Listener listener; private final Handler ui = new Handler(Looper.getMainLooper());
  private final float[] u = new float[Rays.SIZE], waves = new float[Rays.MAX * 4], rot = new float[4];
  private int beam, dust, w = 1, h = 1, frames, level; private float cost; private boolean ok;

  RaysView(Context c, Rays r, Listener l) {
    super(c); rays = r; listener = l;
    setEGLContextClientVersion(3); setEGLConfigChooser(8, 8, 8, 0, 0, 0); setPreserveEGLContextOnPause(true);
    getHolder().setFixedSize(LEVEL[0][0], LEVEL[0][1]);
    setRenderer(this); setRenderMode(RENDERMODE_WHEN_DIRTY); setFocusable(false);
  }
  private String asset(String n) throws IOException {
    InputStream in = getContext().getAssets().open(n); ByteArrayOutputStream o = new ByteArrayOutputStream();
    byte[] b = new byte[8192]; for (int k; (k = in.read(b)) > 0; ) o.write(b, 0, k); in.close(); return o.toString("UTF-8");
  }
  private int program(String vert, String frag) throws IOException {
    int p = GLES30.glCreateProgram(); int[] s = new int[1];
    for (int i = 0; i < 2; i++) {
      int sh = GLES30.glCreateShader(i == 0 ? GLES30.GL_VERTEX_SHADER : GLES30.GL_FRAGMENT_SHADER);
      GLES30.glShaderSource(sh, asset(i == 0 ? vert : frag)); GLES30.glCompileShader(sh);
      GLES30.glGetShaderiv(sh, GLES30.GL_COMPILE_STATUS, s, 0);
      if (s[0] == 0) throw new IOException((i == 0 ? vert : frag) + ": " + GLES30.glGetShaderInfoLog(sh));
      GLES30.glAttachShader(p, sh); GLES30.glDeleteShader(sh);
    }
    GLES30.glLinkProgram(p); GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, s, 0);
    if (s[0] == 0) throw new IOException(GLES30.glGetProgramInfoLog(p));
    return p;
  }
  public void onSurfaceCreated(GL10 g, EGLConfig c) {
    frames = 0;
    try { beam = program("screen.vert", "beam.frag"); dust = program("dust.vert", "dust.frag"); ok = true; }
    catch (final Exception e) { ok = false; ui.post(new Runnable() { public void run() { listener.failed(String.valueOf(e.getMessage())); } }); }
  }
  public void onSurfaceChanged(GL10 g, int x, int y) { w = x; h = y; GLES30.glViewport(0, 0, x, y); }
  private int at(int p, String n) { return GLES30.glGetUniformLocation(p, n); }
  private void bind(int p) {
    float aspect = (float) w / h, cs = (float) Math.cos(u[3]), sn = (float) Math.sin(u[3]); int n = (int) u[4];
    rot[0] = rot[3] = cs; rot[1] = -sn; rot[2] = sn;
    GLES30.glUseProgram(p);
    GLES30.glUniform2f(at(p, "resolution"), w, h); GLES30.glUniform2f(at(p, "source"), .5f * aspect, 0);
    GLES30.glUniformMatrix2fv(at(p, "rotation"), 1, false, rot, 0); GLES30.glUniform2f(at(p, "scale"), SPREAD, LENGTH);
    GLES30.glUniform1f(at(p, "time"), u[0]); GLES30.glUniform1f(at(p, "reveal"), u[2]);
    GLES30.glUniform1f(at(p, "rays"), 12); GLES30.glUniform1f(at(p, "intensity"), INTENSITY);
    GLES30.glUniform3f(at(p, "tint"), u[6], u[7], u[8]); GLES30.glUniform1i(at(p, "light"), 0);
    GLES30.glUniform1i(at(p, "waveCount"), n);
    if (n > 0) { System.arraycopy(u, 12, waves, 0, waves.length); GLES30.glUniform4fv(at(p, "waves"), Rays.MAX, waves, 0); }
  }
  static final float SPREAD = 1.3f, LENGTH = 1.05f, INTENSITY = .85f;
  public void onDrawFrame(GL10 g) {
    if (!ok) { GLES30.glClearColor(0, 0, 0, 1); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT); return; }
    long t = SystemClock.elapsedRealtimeNanos(); rays.read(u);
    GLES30.glDisable(GLES30.GL_BLEND); bind(beam); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3);
    GLES30.glEnable(GLES30.GL_BLEND); GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE); bind(dust);
    GLES30.glUniform3f(at(dust, "dustColor"), u[9], u[10], u[11]); GLES30.glUniform1f(at(dust, "size"), 1);
    GLES30.glUniform1f(at(dust, "clock"), u[1]);
    GLES30.glUniform4f(at(dust, "pointer"), .5f * w / h, Ui.CY / 1080f, .30f, u[5]);
    GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLE_STRIP, 0, 4, LEVEL[level][2]);
    if (++frames == 45) { Log.w("Raydial", "background ok, " + GLES30.glGetString(GLES30.GL_RENDERER)); ui.post(new Runnable() { public void run() { listener.works(); } }); }
    if (frames > 30 && frames % 8 == 0) {           // the frame is too expensive: lower the detail so nothing stutters
      GLES30.glFinish(); float ms = (SystemClock.elapsedRealtimeNanos() - t) / 1e6f;
      cost = cost == 0 ? ms : cost * .8f + ms * .2f;
      if (cost > 9 && frames > 110 && level < LEVEL.length - 1) {
        final int n = ++level; Log.w("Raydial", String.format(java.util.Locale.US, "frame costs %.1f ms, detail lowered to level %d", cost, n)); cost = 0; frames = 91;
        ui.post(new Runnable() { public void run() { getHolder().setFixedSize(LEVEL[n][0], LEVEL[n][1]); } });
      }
    }
  }
}
