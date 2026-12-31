package io.duoreader;

import android.animation.ValueAnimator;
import android.graphics.*;

/** A brief reflection travels out from the binding as a book opens. Both panels share one clock. */
final class OpeningLight {
  private final ReaderApp app;
  private final Paint paint = new Paint();
  private final LinearGradient light = new LinearGradient(-1, 0, 1, 0,
      new int[]{0x00000000, 0x1c462a12, 0x48ffe5ad, 0x88fff5db, 0x30fff3dc, 0x00fff5db},
      new float[]{0, .32f, .46f, .50f, .61f, 1}, Shader.TileMode.CLAMP);
  private final ValueAnimator clock = ValueAnimator.ofFloat(0, 1);
  private Library.Entry opened;
  private float progress = 1;

  OpeningLight(ReaderApp app) {
    this.app = app;
    paint.setShader(light);
    clock.setDuration(480);
    clock.addUpdateListener(animation -> {
      progress = (float) animation.getAnimatedValue();
      invalidate();
    });
  }

  void update() {
    Library.Entry book = app.readingDocument() ? app.current : null;
    if (opened == book) return;
    stop();
    opened = book;
    if (book != null && app.motionEnabled() && app.paper != 2) clock.start();
  }

  void stop() {
    clock.cancel();
    if (progress < 1) {
      progress = 1;
      invalidate();
    }
  }

  private void invalidate() {
    if (app.mode.equals("comic")) app.comics.invalidatePages();
    else {
      if (app.top != null && app.top.paper != null) app.top.paper.invalidate();
      if (app.controls != null && app.controls.paper != null) app.controls.paper.invalidate();
    }
  }

  void draw(Canvas canvas, int width, int height, boolean lower) {
    if (progress >= 1 || app.paper == 2 || !app.screens.showsPage(lower)) return;
    boolean vertical = app.screens.vertical(app.rotation);
    boolean first = !app.screens.single() && lower == app.screens.smallFirst(app.rotation);
    int extent = vertical ? height : width, span = vertical ? width : height;
    float band = extent * .19f;
    float center = extent * (.02f + .61f * progress);
    paint.setAlpha((int) (255 * Math.sin(Math.PI * Math.sqrt(progress))));
    canvas.save();
    if (vertical) {
      canvas.translate(width, 0);
      canvas.rotate(90);
    }
    if (first) {
      canvas.translate(extent, 0);
      canvas.scale(-1, 1);
    }
    canvas.translate(center, 0);
    canvas.skew(.045f, 0);
    canvas.scale(band, 1);
    canvas.drawRect(-1, 0, 1, span, paint);
    canvas.restore();
  }
}
