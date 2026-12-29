package io.github.adentxxx.raydial;
/** Flat icon with smooth continuous corners. */
class Squircle {
  static final int N = 320;
  static int[] cut(int[] src) {
    int[] out = new int[N * N];
    for (int y = 0, o = 0; y < N; y++) for (int x = 0; x < N; x++, o++) {
      float u = Math.abs((x + .5f) / N * 2 - 1) * 1.006f, v = Math.abs((y + .5f) / N * 2 - 1) * 1.006f;
      float a4 = u * u * u * u, b4 = v * v * v * v, s = a4 * u + b4 * v, d = 1;
      if (s > .5f) { float f = (float) Math.pow(s, .2), k = f * f * f * f; d = (1 - f) * k / (float) Math.sqrt(a4 * a4 + b4 * b4); }
      float al = Math.max(0, Math.min(1, d * N / 2 + .5f));
      out[o] = Math.round(255 * al) << 24 | src[o] & 0xffffff;
    }
    return out;
  }
  static int[] plain(int rgb) { int[] p = new int[N * N]; java.util.Arrays.fill(p, 0xff000000 | rgb); return p; }
  static int dark(int c, float k) { return (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k); }
}
