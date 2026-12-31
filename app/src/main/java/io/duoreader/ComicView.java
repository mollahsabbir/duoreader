package io.duoreader;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.view.animation.DecelerateInterpolator;

/** One independently zoomable scan. Page navigation lives on the smaller display. */
final class ComicView extends View {
  private final ReaderApp app;
  private final boolean lower;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  final ComicViewport viewport = new ComicViewport();
  private final int touchSlop;
  private float downX, downY, lastX, lastY, lastSpan;
  private boolean tracking, pinched, startedAtFit, moved;
  private ValueAnimator returnToFit;

  ComicView(android.content.Context context, ReaderApp app, boolean lower) {
    super(context);
    this.app = app;
    this.lower = lower;
    touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    // Controller focus would otherwise tint the whole scan with Android's button highlight.
    setDefaultFocusHighlightEnabled(false);
    setContentDescription("Comic page. Pinch to zoom and drag to pan.");
    setOnClickListener(v -> {
      if (lower || app.screens.single()) app.comics.toggleControls();
    });
  }

  @Override
  protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
    resetViewport();
    app.comics.dimensions(lower, width, height);
  }

  @Override
  protected void onDraw(Canvas canvas) {
    canvas.drawColor(app.pageColor());
    Bitmap bitmap = app.comics.page(lower);
    if (app.comics.transition.draw(canvas, lower, bitmap, getWidth(), getHeight())) return;
    if (bitmap != null && !bitmap.isRecycled()) {
      viewport.layout(getWidth(), getHeight(), bitmap);
      canvas.drawBitmap(bitmap, null, viewport.bounds, paint);
    } else {
      paint.setColor(app.ink());
      paint.setTextSize(16 * getResources().getDisplayMetrics().scaledDensity);
      TextPaint text = new TextPaint(paint);
      text.setTextAlign(Paint.Align.LEFT);
      String message = app.comics.message(lower);
      int width = Math.max(1, getWidth() - 48);
      StaticLayout layout =
          StaticLayout.Builder.obtain(message, 0, message.length(), text, width)
              .setAlignment(Layout.Alignment.ALIGN_CENTER)
              .setMaxLines(5)
              .setEllipsize(TextUtils.TruncateAt.END)
              .build();
      canvas.save();
      canvas.translate(24, (getHeight() - layout.getHeight()) / 2f);
      layout.draw(canvas);
      canvas.restore();
    }
    paint.setColor(app.ink());
    paint.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
    paint.setTextAlign(Paint.Align.RIGHT);
    canvas.drawText(app.comics.label(lower), getWidth() - 12, getHeight() - 12, paint);
    if (bitmap != null) app.opening.draw(canvas, getWidth(), getHeight(), lower);
  }

  @Override
  public boolean onTouchEvent(MotionEvent event) {
    int action = event.getActionMasked();
    if (action == MotionEvent.ACTION_DOWN) {
      app.opening.stop();
      app.comics.transition.cancel();
      stopAnimation();
      tracking = true;
      pinched = moved = false;
      startedAtFit = viewport.zoom == 1;
      downX = lastX = event.getX();
      downY = lastY = event.getY();
      lastSpan = 0;
      return true;
    }
    if (!tracking) return true;
    if (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_POINTER_DOWN
        || action == MotionEvent.ACTION_POINTER_UP) {
      trackPointers(event);
    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
      tracking = false;
      if (action == MotionEvent.ACTION_UP && (lower || app.screens.single()) && !pinched) {
        float dx = event.getX() - downX, dy = event.getY() - downY;
        boolean vertical = (app.stacked() || app.screens.vertical(app.rotation))
            && Math.abs(dy) > Math.abs(dx);
        float travel = vertical ? dy : dx;
        if (startedAtFit && (vertical || Math.abs(dx) > Math.abs(dy))
            && Math.abs(travel) > (vertical ? getHeight() : getWidth()) * .12f)
          app.comics.turn(travel < 0 ? 1 : -1);
        else if (!moved && Math.abs(dx) <= touchSlop && Math.abs(dy) <= touchSlop)
          performClick();
      }
      if (viewport.zoom < 1) animateToFit();
    }
    return true;
  }

  private void trackPointers(MotionEvent event) {
    int action = event.getActionMasked();
    // Rebase the focus whenever fingers change, including when the first finger lifts.
    int lifted = action == MotionEvent.ACTION_POINTER_UP ? event.getActionIndex() : -1;
    int first = lifted == 0 ? 1 : 0;
    int second = first + 1;
    if (second == lifted) second++;
    float x = event.getX(first), y = event.getY(first), span = 0;
    if (second < event.getPointerCount()) {
      float dx = event.getX(second) - x, dy = event.getY(second) - y;
      span = (float) Math.hypot(dx, dy);
      x += dx / 2;
      y += dy / 2;
      pinched = true;
    }
    if (action == MotionEvent.ACTION_MOVE) {
      moved |= Math.abs(x - downX) > touchSlop || Math.abs(y - downY) > touchSlop;
      Bitmap page = app.comics.page(lower);
      if (page != null && (pinched || !startedAtFit && moved)) {
        viewport.layout(getWidth(), getHeight(), page);
        float factor = lastSpan > 0 && span > 0 ? span / lastSpan : 1;
        viewport.transform(lastX, lastY, x, y, factor);
        if (viewport.zoom > 1.2f) app.comics.requestDetail(lower);
        invalidate();
      }
    }
    lastX = x;
    lastY = y;
    lastSpan = span;
  }

  private void animateToFit() {
    float zoom = viewport.zoom, x = viewport.panX, y = viewport.panY;
    returnToFit = ValueAnimator.ofFloat(0, 1);
    returnToFit.setDuration(240);
    returnToFit.setInterpolator(new DecelerateInterpolator());
    returnToFit.addUpdateListener(a -> {
      float remaining = 1 - (float) a.getAnimatedValue();
      viewport.place(1 + (zoom - 1) * remaining, x * remaining, y * remaining);
      invalidate();
    });
    returnToFit.start();
  }

  private void stopAnimation() {
    if (returnToFit == null) return;
    returnToFit.removeAllUpdateListeners();
    returnToFit.cancel();
    returnToFit = null;
  }

  void resetViewport() {
    stopAnimation();
    tracking = false;
    viewport.place(1, 0, 0);
    invalidate();
  }

  @Override
  protected void onDetachedFromWindow() {
    resetViewport();
    super.onDetachedFromWindow();
  }
}
