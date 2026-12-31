package io.duoreader;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.text.*;
import android.view.View;

/** Artwork fills the tile without cropping. Missing covers get a legible, themed jacket. */
final class CoverTile extends View {
  private final ReaderApp app;
  private Library.Entry entry;

  CoverTile(Context context, ReaderApp app) {
    super(context);
    this.app = app;
    setTag(R.id.book_row_holder, this);
  }

  void bind(Library.Entry item) {
    entry = item;
    setTag(item);
    setActivated(app.selected != null && app.selected.uri.equals(item.uri));
    setContentDescription(app.displayTitle(item) + (item.folder ? ", collection" : "")
        + (isActivated() ? ", selected. Tap to open" : ", tap to preview"));
    invalidate();
  }

  @Override
  protected void onMeasure(int width, int height) {
    int w = MeasureSpec.getSize(width);
    setMeasuredDimension(w, Math.round(w * 1.46f));
  }

  @Override
  protected void onDraw(Canvas canvas) {
    drawCover(this, canvas, app, entry, true);
    if (isActivated() || isPressed()) {
      Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
      float d = getResources().getDisplayMetrics().density;
      edge.setStyle(Paint.Style.STROKE);
      edge.setStrokeWidth(3 * d);
      edge.setColor(app.libraryTheme().stick);
      canvas.drawRoundRect(1.5f * d, 1.5f * d, getWidth() - 1.5f * d, getHeight() - 1.5f * d,
          5 * d, 5 * d, edge);
    }
  }

  static void drawCover(View view, Canvas canvas, ReaderApp app, Library.Entry book, boolean tile) {
    LibraryTheme theme = app.libraryTheme();
    canvas.drawColor(tile ? theme.deep : Color.BLACK);
    if (book == null) return;
    Bitmap image = book.heroCover != null ? book.heroCover : book.cover;
    float d = view.getResources().getDisplayMetrics().density;
    float w = view.getWidth(), h = view.getHeight(), inset = tile ? 4 * d : 0;
    float ratio = image == null ? .69f : image.getWidth() / (float) image.getHeight();
    float width = Math.min(w - 2 * inset, (h - 2 * inset) * ratio);
    if (width < 1) return;
    float height = width / ratio;
    canvas.save();
    canvas.translate((w - width) / 2, (h - height) / 2);
    if (image != null) {
      canvas.drawBitmap(image, null, new RectF(0, 0, width, height),
          new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
    } else {
      Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
      paint.setColor(book.folder ? theme.soft : theme.surface);
      canvas.drawRect(0, 0, width, height, paint);
      paint.setColor(theme.accent);
      canvas.drawRect(0, 0, width, height * .024f, paint);
      int size = (int) (width * .41f);
      String icon = book.folder ? app.collectionIcon(book.uri) : "book";
      Drawable art = CollectionIcons.icon(view.getContext(), icon, theme, size);
      int x = (int) ((width - size) / 2), y = (int) (height * .18f);
      art.setBounds(x, y, x + size, y + size);
      art.draw(canvas);
      TextPaint ink = new TextPaint(Paint.ANTI_ALIAS_FLAG);
      ink.setTextSize(Math.min(34 * d, width * .126f));
      ink.setColor(theme.ink);
      ink.setTypeface(Typeface.create(book.folder ? "sans-serif-medium" : "serif", 0));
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
