package io.duoreader;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Miniatures of the two actual page areas and what a single turn reveals. */
final class LayoutIcon extends Drawable {
  enum Kind { BOTH, LARGE, SMALL, FULL, EQUAL, SPREAD, STEP, COVER, BLACK, APPS }

  private final Kind kind;
  private final int rotation;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

  LayoutIcon(Kind kind, int rotation, int color, int height) {
    this.kind = kind;
    this.rotation = rotation;
    paint.setColor(color);
    paint.setStrokeCap(Paint.Cap.ROUND);
    paint.setStrokeWidth(1.5f);
    paint.setTextAlign(Paint.Align.CENTER);
    paint.setTypeface(Typeface.DEFAULT_BOLD);
    paint.setTextSize(11);
    setBounds(0, 0, height * 3, height);
  }

  @Override
  public void draw(Canvas canvas) {
    canvas.save();
    canvas.translate(getBounds().left, getBounds().top);
    canvas.scale(getBounds().width() / 90f, getBounds().height() / 30f);
    paint.setStyle(Paint.Style.STROKE);
    switch (kind) {
      case SPREAD:
      case STEP:
        numbered(canvas, 2, 1);
        numbered(canvas, 54, kind == Kind.STEP ? 2 : 3);
        canvas.drawLine(39, 15, 50, 15, paint);
        canvas.drawLine(46, 11, 50, 15, paint);
        canvas.drawLine(46, 19, 50, 15, paint);
        break;
      case COVER:
        canvas.drawRoundRect(35, 2, 55, 28, 2, 2, paint);
        canvas.drawLine(38, 7, 52, 7, paint);
        canvas.drawCircle(49, 13, 2, paint);
        canvas.drawLine(35, 23, 42, 15, paint);
        canvas.drawLine(42, 15, 48, 22, paint);
        canvas.drawLine(46, 20, 51, 17, paint);
        canvas.drawLine(51, 17, 55, 22, paint);
        break;
      case BLACK:
        canvas.drawRoundRect(33, 5, 57, 25, 2, 2, paint);
        int color = paint.getColor();
        paint.setColor(Color.BLACK);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(34, 6, 56, 24, paint);
        paint.setColor(color);
        break;
      case APPS:
        canvas.drawRoundRect(30, 8, 51, 25, 2, 2, paint);
        canvas.drawLine(30, 13, 51, 13, paint);
        canvas.drawLine(38, 4, 57, 4, paint);
        canvas.drawLine(57, 4, 57, 19, paint);
        break;
      default:
        pair(canvas);
    }
    canvas.restore();
  }

  private void pair(Canvas canvas) {
    boolean portrait = ReadingOrientation.swapsAxes(rotation);
    if (portrait) {
      int big = rotation == 90 ? 25 : 47, small = 72 - big;
      canvas.drawRoundRect(big, 1, big + 18, 29, 2, 2, paint);
      canvas.drawRoundRect(small, 5, small + 18, 25, 2, 2, paint);
      if (kind == Kind.EQUAL) {
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(big, 2, big + 18, 5, paint);
        canvas.drawRect(big, 25, big + 18, 28, paint);
      }
      if (kind != Kind.SMALL) lines(canvas, big + 4, 15, 10, kind == Kind.EQUAL ? 4 : 6);
      if (kind != Kind.LARGE) lines(canvas, small + 4, 15, 10, 4);
    } else {
      int big = rotation == 0 ? 1 : 17, small = 18 - big;
      canvas.drawRoundRect(33, big, 57, big + 12, 1, 1, paint);
      canvas.drawRoundRect(36, small, 54, small + 12, 1, 1, paint);
      if (kind == Kind.EQUAL) {
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(33, big, 36, big + 12, paint);
        canvas.drawRect(54, big, 57, big + 12, paint);
      }
      if (kind != Kind.SMALL) lines(canvas, kind == Kind.EQUAL ? 40 : 37,
          big + 6, kind == Kind.EQUAL ? 10 : 16, 2);
      if (kind != Kind.LARGE) lines(canvas, 40, small + 6, 10, 2);
    }
  }

  private void lines(Canvas canvas, int x, int center, int width, int count) {
    paint.setStyle(Paint.Style.STROKE);
    for (int i = 0; i < count; i++) {
      int y = center + 4 * i - 2 * (count - 1);
      canvas.drawLine(x, y, x + width - (i == count - 1 ? 4 : 0), y, paint);
    }
  }

  private void numbered(Canvas canvas, int x, int page) {
    paint.setStyle(Paint.Style.STROKE);
    if (!ReadingOrientation.swapsAxes(rotation)) {
      canvas.drawRoundRect(x + 6, 1, x + 27, 29, 2, 2, paint);
      canvas.drawLine(x + 6, 15, x + 27, 15, paint);
      paint.setStyle(Paint.Style.FILL);
      canvas.drawText(String.valueOf(page), x + 16.5f, 12, paint);
      canvas.drawText(String.valueOf(page + 1), x + 16.5f, 26, paint);
      paint.setStyle(Paint.Style.STROKE);
      return;
    }
    canvas.drawRoundRect(x, 4, x + 33, 26, 2, 2, paint);
    canvas.drawLine(x + 16.5f, 4, x + 16.5f, 26, paint);
    paint.setStyle(Paint.Style.FILL);
    canvas.drawText(String.valueOf(page), x + 8, 19, paint);
    canvas.drawText(String.valueOf(page + 1), x + 25, 19, paint);
    paint.setStyle(Paint.Style.STROKE);
  }

  @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
  @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
  @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
