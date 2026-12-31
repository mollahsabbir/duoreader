package io.duoreader;

import android.graphics.RectF;

/** How an image is placed inside a shelf jacket. Previews always fit the complete image. */
enum ShelfScale {
  HEIGHT("Height", "Match the height. Wide covers lose their sides."),
  FIT("Fit", "Show the whole cover with space around it if needed."),
  FILL("Fill", "Fill the frame by cropping the edges, without distortion."),
  STRETCH("Stretch", "Fill the frame without cropping. Proportions can change.");

  final String label, hint;

  ShelfScale(String label, String hint) {
    this.label = label;
    this.hint = hint;
  }

  static ShelfScale stored(String name) {
    for (ShelfScale choice : values()) if (choice.name().equals(name)) return choice;
    return HEIGHT;
  }

  RectF bounds(float width, float height, float ratio) {
    if (this == STRETCH) return new RectF(0, 0, width, height);
    float h = height;
    if (this == FIT) h = Math.min(height, width / ratio);
    if (this == FILL) h = Math.max(height, width / ratio);
    float x = (width - h * ratio) / 2, y = (height - h) / 2;
    return new RectF(x, y, width - x, height - y);
  }
}
