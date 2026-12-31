package io.duoreader;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.*;

/** Move fitted scans together once decoding has caught up. No full-screen snapshot copies. */
final class ComicTurn {
  private final ReaderApp app;
  private final Runnable invalidate;
  private final Runnable timeout = this::cancel;
  private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
  private final ComicViewport fit = new ComicViewport();
  private Bitmap upper, lower;
  private ValueAnimator clock;
  private int direction;
  private float progress;

  ComicTurn(ReaderApp app, Runnable invalidate) {
    this.app = app;
    this.invalidate = invalidate;
  }

  void begin(Bitmap upper, Bitmap lower, int direction) {
    this.upper = upper;
    this.lower = lower;
    this.direction = direction;
    progress = 0;
    // A slow or failed decoder must not leave stale scans covering the loading/error state.
    app.main.postDelayed(timeout, 450);
  }

  void ready() {
    if (direction == 0 || clock != null) return;
    app.main.removeCallbacks(timeout);
    clock = ValueAnimator.ofFloat(0, 1);
    clock.setDuration(app.stacked() ? 230 : 190);
    clock.addUpdateListener(a -> {
      progress = (float) a.getAnimatedValue();
      invalidate.run();
    });
    clock.addListener(new AnimatorListenerAdapter() {
      @Override public void onAnimationEnd(Animator animation) {
        cancel();
      }
    });
    clock.start();
  }

  boolean active() {
    return direction != 0;
  }

  void cancel() {
    if (!active()) return;
    direction = 0;
    app.main.removeCallbacks(timeout);
    if (clock != null) {
      clock.removeAllListeners();
      clock.removeAllUpdateListeners();
      clock.cancel();
      clock = null;
    }
    upper = lower = null;
    invalidate.run();
  }

  boolean draw(Canvas canvas, boolean small, Bitmap next, int width, int height) {
    if (!active()) return false;
    boolean vertical = app.screens.vertical(app.rotation);
    int dx = vertical ? 0 : direction * width;
    int dy = vertical ? direction * height : 0;
    int x = -Math.round(dx * progress), y = -Math.round(dy * progress);
    scan(canvas, small ? lower : upper, x, y, width, height);
    scan(canvas, next, x + dx, y + dy, width, height);
    return true;
  }

  private void scan(Canvas canvas, Bitmap bitmap, int x, int y, int width, int height) {
    if (bitmap == null || bitmap.isRecycled()) return;
    fit.layout(width, height, bitmap);
    fit.bounds.offset(x, y);
    canvas.drawBitmap(bitmap, null, fit.bounds, paint);
  }
}
