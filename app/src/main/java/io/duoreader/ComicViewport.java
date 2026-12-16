package io.duoreader;

import android.graphics.Bitmap;
import android.graphics.RectF;

/** Fit-relative scale and translation for a single scan in local display coordinates. */
final class ComicViewport {
  final RectF bounds = new RectF();
  float zoom = 1, panX, panY;
  private float width, height, fitWidth, fitHeight;

  void layout(int width, int height, Bitmap page) {
    this.width = width;
    this.height = height;
    float fit = Math.min(width / (float) page.getWidth(), height / (float) page.getHeight());
    fitWidth = fit * page.getWidth();
    fitHeight = fit * page.getHeight();
    place(zoom, panX, panY);
  }

  void transform(float fromX, float fromY, float toX, float toY, float factor) {
    float next = Math.max(.5f, Math.min(4f, zoom * factor));
    float ratio = next / zoom;
    place(next,
        toX - width / 2 - (fromX - width / 2 - panX) * ratio,
        toY - height / 2 - (fromY - height / 2 - panY) * ratio);
  }

  void place(float scale, float x, float y) {
    zoom = scale;
    float w = fitWidth * zoom, h = fitHeight * zoom;
    float limitX = zoom < 1 ? (fitWidth - w) / 2 : Math.max(0, (w - width) / 2);
    float limitY = zoom < 1 ? (fitHeight - h) / 2 : Math.max(0, (h - height) / 2);
    panX = Math.max(-limitX, Math.min(limitX, x));
    panY = Math.max(-limitY, Math.min(limitY, y));
    float left = (width - w) / 2 + panX, top = (height - h) / 2 + panY;
    bounds.set(left, top, left + w, top + h);
  }
}
