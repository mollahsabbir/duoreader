package io.duoreader;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.widget.GridView;

/** A shelf fills the space below the toolbar, including when the controls move to the other panel. */
final class CoverGrid extends GridView {
  private final ReaderUi ui;
  private final Paint scroll = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int gap;
  private int columns, rows;
  int tileHeight;

  CoverGrid(ReaderUi ui) {
    super(ui.activity);
    this.ui = ui;
    gap = ui.dp(6);
    setHorizontalSpacing(gap);
    setVerticalSpacing(gap);
    setColumnWidth(1);
    setStretchMode(STRETCH_COLUMN_WIDTH);
    setSelector(new ColorDrawable(Color.TRANSPARENT));
    setVerticalScrollBarEnabled(false);
    setVerticalFadingEdgeEnabled(false);
    scroll.setColor(0x80d9d6ea);
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
    boolean portrait = ReadingOrientation.swapsAxes(ui.app.rotation);
    rows = portrait ? 3 : 2;
    int count = portrait ? 3 : width >= height * 1.65f ? 5 : 4;
    if (columns != count) {
      columns = count;
      setNumColumns(columns);
    }
    int top = ui.dp(3), bottom = ui.dp(8);
    tileHeight = Math.max(1, (height - top - bottom - (rows - 1) * gap) / rows);
    // On wide panels share the spare space between the outer margins and the covers.
    int side = Math.max(ui.dp(10),
        (width - Math.round(columns * tileHeight * .75f) - (columns - 1) * gap) / 2);
    setPadding(side, top, side, bottom);
    super.onMeasure(widthSpec, heightSpec);
  }

  void reveal(int position) {
    // Selection is bound by the adapter. GridView.setSelection would recenter a visible row.
    int index = position - getFirstVisiblePosition();
    View tile = getChildAt(index);
    if (tile != null && tile.getTop() >= getPaddingTop()
        && tile.getBottom() <= getHeight() - getPaddingBottom()) return;
    boolean above = index < 0 || tile != null && tile.getTop() < getPaddingTop();
    setSelectionFromTop(position, above ? 0 : (rows - 1) * (tileHeight + gap));
  }

  @Override
  protected void dispatchDraw(Canvas canvas) {
    super.dispatchDraw(canvas);
    if (columns == 0 || getCount() <= columns * rows || getChildCount() == 0) return;
    int total = (getCount() + columns - 1) / columns;
    float offset = getFirstVisiblePosition() / columns
        + (getPaddingTop() - getChildAt(0).getTop()) / (float) (tileHeight + gap);
    float track = getHeight() - getPaddingTop() - getPaddingBottom();
    float thumb = Math.max(ui.dp(18), track * rows / total);
    float progress = Math.max(0, Math.min(1, offset / (total - rows)));
    float y = getPaddingTop() + progress * (track - thumb);
    float x = getWidth() - ui.dp(5), radius = ui.dp(1);
    canvas.drawRoundRect(x, y, x + radius * 2, y + thumb, radius, radius, scroll);
  }
}
