package io.github.adentxxx.raydial;
/** Drawing primitives in 1920x1080 coordinates, whatever the real screen size. */
interface Painter {
  void box(float l, float t, float r, float b, float rad, int argb);
  void ring(float l, float t, float r, float b, float rad, float width, int argb);
  void text(String s, float cx, float baseline, float size, int weight, int argb); // 0 clock, 1 regular, 2 semibold
  float width(String s, float size, int weight);
  void image(Object img, float cx, float cy, float size, float alpha);
}
