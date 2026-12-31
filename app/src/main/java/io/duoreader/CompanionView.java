package io.duoreader;

import android.content.Context;
import android.graphics.*;
import android.widget.FrameLayout;
import io.duoreader.ReadingScreens.Other;

/** The spare display follows the library selection or the currently open document. */
final class CompanionView extends FrameLayout {
  private final ReaderApp app;
  private ReadingIndex index;

  CompanionView(Context context, ReaderApp app) {
    super(context);
    this.app = app;
    setWillNotDraw(false);
  }

  void refresh() {
    if (app.readingDocument() && app.otherScreen.index()) {
      if (index == null) {
        index = new ReadingIndex(getContext(), app);
        addView(index, new LayoutParams(-1, -1));
      }
      index.refresh();
    } else if (index != null) {
      removeView(index);
      index = null;
    }
    invalidate();
  }

  @Override
  protected void onDraw(Canvas canvas) {
    canvas.drawColor(Color.BLACK);
    if (app.otherScreen == Other.BLACK || app.otherScreen == Other.APPS) return;
    if (app.mode.equals("library")) LibraryPreview.draw(this, canvas, app);
    else if (app.otherScreen == Other.COVER) CoverTile.drawCover(this, canvas, app, app.current, false);
  }
}
