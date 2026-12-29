package io.github.adentxxx.raydial;
/** Fallback background without OpenGL: a moving gradient computed in a tiny bitmap and stretched to full screen, so it is almost free. */
class Glow {
  static final int W = 96, H = 54;
  final int[] px = new int[W * H];
  private final float[][] c = new float[3][3];
  private float t = 20; private boolean ready;
  private static final float[][] B = { // x, y, swing x, y, speed x, y, phase, radius, strength, colour
    {4.0f, 7.6f, 3.0f, 1.3f, .31f, .43f, 0.0f, 4.6f, 1.25f, 0},
    {12.4f, 7.0f, 2.8f, 1.6f, .27f, .37f, 2.1f, 4.2f, 1.05f, 1},
    {8.5f, 4.6f, 4.2f, 1.7f, .22f, .33f, 4.0f, 3.4f, .55f, 2},
    {14.5f, 1.6f, 2.2f, 1.2f, .35f, .25f, 1.2f, 3.0f, .45f, 0}};
  private final float[] row = new float[H], col = new float[W], mask = new float[W * H];
  Glow() {
    for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
      float u = (x + .5f) / W * 2 - 1, v = (y + .5f) / H;
      mask[y * W + x] = (1 - .34f * u * u) * (.60f + .40f * smooth(v / .62f));   // darker at the edges and under the clock
    }
  }
  static float smooth(float v) { v = Math.max(0, Math.min(1, v)); return v * v * (3 - 2 * v); }

  void step(float dt, float spin, int[] pal) {
    t += dt * (1 + Math.min(4, spin * .5f));
    float k = ready ? 1 - (float) Math.exp(-dt * 3.2f) : 1; ready = true;
    for (int i = 0; i < 3; i++) {
      float r = (pal[i] >> 16 & 255) / 255f, g = (pal[i] >> 8 & 255) / 255f, b = (pal[i] & 255) / 255f;
      float lum = .2126f * r * r + .7152f * g * g + .0722f * b * b;      // bright colours are toned down to keep text readable
      float q = lum > .13f ? (float) Math.sqrt(.13f / lum) : 1;
      for (int j = 0; j < 3; j++) c[i][j] += ((pal[i] >> (16 - 8 * j) & 255) * q - c[i][j]) * k;
    }
  }
  void render() {
    for (int y = 0; y < H; y++) row[y] = 1.1f * (float) Math.sin(y * 9f / H * .55f + t * .33f);
    for (int x = 0; x < W; x++) col[x] = .9f * (float) Math.sin(x * 16f / W * .42f + t * .27f);
    int n = B.length; float[] bx = new float[n], by = new float[n], ir = new float[n];
    for (int i = 0; i < n; i++) {
      float[] b = B[i];
      bx[i] = b[0] + b[2] * (float) Math.sin(t * b[4] + b[6]); by[i] = b[1] + b[3] * (float) Math.cos(t * b[5] + b[6]);
      ir[i] = 1 / (b[7] * b[7]);
    }
    for (int y = 0, o = 0; y < H; y++) for (int x = 0; x < W; x++, o++) {
      float wx = x * 16f / W + row[y], wy = y * 9f / H + col[x], sum = .55f;
      float r = c[0][0] * .06f, g = c[0][1] * .06f, b = c[0][2] * .06f;
      for (int i = 0; i < n; i++) {
        float dx = wx - bx[i], dy = wy - by[i], q = 1 + (dx * dx + dy * dy) * ir[i], w = B[i][8] / (q * q);
        float[] p = c[(int) B[i][9]]; r += w * p[0]; g += w * p[1]; b += w * p[2]; sum += w;
      }
      float m = mask[o] / sum;
      px[o] = 0xff000000 | (int) (r * m + .5f) << 16 | (int) (g * m + .5f) << 8 | (int) (b * m + .5f);
    }
  }

  /** Three background colours picked from the pixels of an icon. */
  static int[] palette(int[] p) {
    float[] w = new float[24], hs = new float[24], ss = new float[24]; float all = 0, seen = 0;
    for (int i = 0; i < p.length; i += 3) {
      if ((p[i] >>> 24) < 200) continue; seen++;
      float r = (p[i] >> 16 & 255) / 255f, g = (p[i] >> 8 & 255) / 255f, b = (p[i] & 255) / 255f;
      float mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b)), d = mx - mn;
      if (mx < .12f || d / mx < .22f) continue;
      float h = mx == r ? ((g - b) / d + 6) % 6 : mx == g ? (b - r) / d + 2 : (r - g) / d + 4;
      float k = d; int q = (int) (h * 4) % 24; w[q] += k; hs[q] += k * h; ss[q] += k * d / mx; all += k;
    }
    if (seen == 0 || all / seen < .015f) return new int[]{0x56708f, 0x6b6796, 0x3f8391};   // black-and-white icon
    int a = 0; for (int i = 1; i < 24; i++) if (w[i] > w[a]) a = i;
    int b = -1; for (int i = 0; i < 24; i++) { int d = Math.abs(i - a); d = Math.min(d, 24 - d);
      if (d >= 3 && w[i] > .12f * all && (b < 0 || w[i] > w[b])) b = i; }
    float h = hs[a] / w[a], s = ss[a] / w[a];
    int c1 = b >= 0 ? hsv(hs[b] / w[b], ss[b] / w[b], .85f) : hsv(h + .5f, s, .85f);
    return new int[]{hsv(h, s, .92f), c1, hsv(h - .55f, s, .75f)};
  }
  static int hsv(float h, float s, float v) {
    h = (h % 6 + 6) % 6; s = Math.max(.55f, Math.min(.92f, s)); float f = h - (int) h;
    float p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f)), r, g, b;
    switch ((int) h) { case 0: r = v; g = t; b = p; break; case 1: r = q; g = v; b = p; break; case 2: r = p; g = v; b = t; break;
      case 3: r = p; g = q; b = v; break; case 4: r = t; g = p; b = v; break; default: r = v; g = p; b = q; }
    return Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
  }
}
