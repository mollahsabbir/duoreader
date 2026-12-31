package io.duoreader;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.text.*;
import android.view.View;

/** A uniform jacket on the shelf and a full, uncropped image on the preview display. */
final class CoverTile extends View {
  private final ReaderApp app;
  private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path corners = new Path();
  private Library.Entry entry;

  CoverTile(Context context, ReaderApp app) {
    super(context);
    this.app = app;
    outline.setStyle(Paint.Style.STROKE);
    outline.setStrokeWidth(2.4f * getResources().getDisplayMetrics().density);
    setTag(R.id.book_row_holder, this);
  }

  void bind(Library.Entry item) {
    entry = item;
    setTag(item);
    setActivated(app.selected != null && app.selected.uri.equals(item.uri));
    boolean preview = !item.folder && !isActivated() && app.libraryPreview();
    setContentDescription(app.displayTitle(item) + (item.folder ? ", collection" : "")
        + (isActivated() ? ", selected" : "") + (preview ? ". Tap to preview" : ". Tap to open"));
    invalidate();
  }

  @Override
  protected void onDraw(Canvas canvas) {
    drawCover(this, canvas, app, entry);
  }

  private void frame(Canvas canvas, float width, float height, float d) {
    if (isActivated() || isPressed()) {
      int color = app.libraryTheme().accent;
      outline.setColor(Color.luminance(color) >= .32 ? color : 0xffbbaaff);
      float gap = 2.6f * d;
      canvas.drawRoundRect(-gap, -gap, width + gap, height + gap, 6 * d, 6 * d, outline);
    }
    corners.rewind();
    corners.addRoundRect(0, 0, width, height, 3 * d, 3 * d, Path.Direction.CW);
    canvas.clipPath(corners);
    canvas.drawColor(0xff24242a);
  }

  static void drawCover(View view, Canvas canvas, ReaderApp app, Library.Entry book) {
    LibraryTheme theme = app.libraryTheme();
    canvas.drawColor(Color.BLACK);
    if (book == null) return;
    Bitmap image = book.heroCover != null ? book.heroCover : book.cover;
    float d = view.getResources().getDisplayMetrics().density;
    float w = view.getWidth(), h = view.getHeight();
    float ratio = image == null ? 2f / 3 : image.getWidth() / (float) image.getHeight();
    float width, height;
    if (view instanceof CoverTile) {
      // Reserve room for the outline. The frame must not resize when artwork loads.
      width = Math.min(w - 8 * d, (h - 8 * d) * 2 / 3);
      height = width * 1.5f;
    } else {
      width = Math.min(w, h * ratio);
      height = width / ratio;
    }
    if (width < 1 || height < 1) return;
    canvas.save();
    canvas.translate((w - width) / 2, (h - height) / 2);
    if (view instanceof CoverTile) ((CoverTile) view).frame(canvas, width, height, d);
    if (image != null) {
      ShelfScale scale = view instanceof CoverTile ? app.shelfScale : ShelfScale.FIT;
      canvas.drawBitmap(image, null, scale.bounds(width, height, ratio),
          new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
    } else if (!book.folder) {
      TitleCover.draw(canvas, width, app.displayTitle(book), book);
    } else {
      Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
      paint.setColor(theme.soft);
      canvas.drawRect(0, 0, width, height, paint);
      paint.setColor(theme.accent);
      canvas.drawRect(0, 0, width, height * .024f, paint);
      int size = (int) (width * .41f);
      String icon = app.collectionIcon(book.uri);
      Drawable art = CollectionIcons.icon(view.getContext(), icon, theme, size);
      int x = (int) ((width - size) / 2), y = (int) (height * .18f);
      art.setBounds(x, y, x + size, y + size);
      art.draw(canvas);
      TextPaint ink = new TextPaint(Paint.ANTI_ALIAS_FLAG);
      ink.setTextSize(Math.min(34 * d, width * .126f));
      ink.setColor(theme.ink);
      ink.setTypeface(Typeface.create("sans-serif-medium", 0));
      String title = app.displayTitle(book);
      StaticLayout label = StaticLayout.Builder.obtain(title, 0, title.length(), ink,
          Math.max(1, (int) (width * .86f))).setAlignment(Layout.Alignment.ALIGN_CENTER)
          .setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).build();
      canvas.translate(width * .07f, height * .56f);
      label.draw(canvas);
    }
    canvas.restore();
  }
}
