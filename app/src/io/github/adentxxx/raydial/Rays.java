package io.github.adentxxx.raydial;
/** State of the ray background: colour, time, ripples from key presses. RaysView draws it on the GPU. */
class Rays {
  static final int MAX = 6, SIZE = 12 + MAX * 4;
  private final float[] w = new float[MAX * 4], tint = new float[3], dust = new float[3];
  private int count; private float time = 12, clock, reveal, tilt, spark, since = 9; private boolean ready;

  synchronized void intro() { reveal = 0; count = 0; spark = 0; tilt = 0; }
  /** Reaction to a key: a light ripple from the active icon. dir is the direction of the turn. */
  synchronized void kick(int kind, int dir) {
    float s = kind == Ui.S_OK ? .75f : kind == Ui.S_MOVE ? .40f : .30f;
    if (kind == Ui.S_MOVE) { if (since < .14f) return; if (since < .3f) s = .24f; }   // weaker while a key is held
    since = 0; spark = Math.max(spark, kind == Ui.S_OK ? .8f : .45f);
    if (count == MAX) { System.arraycopy(w, 4, w, 0, w.length - 4); count--; }
    int o = 4 * count++; w[o] = (960 + dir * 120) / 1080f; w[o + 1] = Ui.CY / 1080f; w[o + 2] = 0; w[o + 3] = s;
  }
  synchronized void step(float dt, float vel, int[] pal) {
    time += dt; clock += dt; since += dt; reveal = Math.min(1, reveal + dt / 1.4f);
    float k = ready ? 1 - (float) Math.exp(-dt * 4) : 1; ready = true;
    float[] a = cap(pal[0], .17f), b = cap(pal[1], .30f);
    for (int i = 0; i < 3; i++) {
      tint[i] += (a[i] - tint[i]) * k; float d = .62f * Math.min(1, a[i] * 1.25f) + .20f * b[i] + .18f; dust[i] += (d - dust[i]) * k;
    }
    tilt += (Math.max(-3.2f, Math.min(3.2f, vel * .42f)) - tilt) * (1 - (float) Math.exp(-dt * 5));   // the rays lean slightly with the wheel
    spark *= (float) Math.exp(-dt * 2.4f); if (spark < .01f) spark = 0;
    for (int i = 0; i < count; i++) w[4 * i + 2] += dt;
    while (count > 0 && w[2] > 2.2f) { System.arraycopy(w, 4, w, 0, w.length - 4); count--; }
  }
  synchronized boolean busy() { return count > 0 || reveal < 1 || spark > .02f || Math.abs(tilt) > .05f; }
  synchronized void read(float[] u) {
    u[0] = time; u[1] = clock; u[2] = reveal; u[3] = (float) Math.toRadians(tilt); u[4] = count; u[5] = spark;
    System.arraycopy(tint, 0, u, 6, 3); System.arraycopy(dust, 0, u, 9, 3); System.arraycopy(w, 0, u, 12, w.length);
  }
  /** Makes all colours equally strong: very bright ones (yellow, lime) are toned down. */
  static float[] cap(int c, float max) {
    float[] v = {(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
    float m = Math.max(.01f, Math.max(v[0], Math.max(v[1], v[2]))); for (int i = 0; i < 3; i++) v[i] /= m;
    float l = .2126f * v[0] * v[0] + .7152f * v[1] * v[1] + .0722f * v[2] * v[2], q = l > max ? (float) Math.sqrt(max / l) : 1;
    for (int i = 0; i < 3; i++) v[i] *= q; return v;
  }
}
