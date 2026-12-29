package io.github.adentxxx.raydial;
class Item {
  static final int APP = 0, MORE = 1, SETTINGS = 2;
  final int kind; final String id; String label; volatile Object img;
  volatile int[] pal = {0x3d6fd6, 0x7a4fd0, 0x1f9bb8};
  String shown; float shownSize;       // label fitted to the icon width
  Item(int kind, String id, String label) {
    this.kind = kind; this.id = id; this.label = label;
    if (kind == MORE) pal = new int[]{0x5b52e0, 0xb04fd8, 0x2f7fe0};
    if (kind == SETTINGS) pal = new int[]{0x4f7196, 0x6a62a8, 0x2f8f9a};
  }
}
