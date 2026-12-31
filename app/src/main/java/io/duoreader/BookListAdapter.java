package io.duoreader;

import android.graphics.Bitmap;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Recycles row views while retaining a stable, adapter-owned dataset snapshot. */
final class BookListAdapter extends BaseAdapter {
  private final ReaderUi ui;
  private List<Library.Entry> items;

  BookListAdapter(ReaderUi ui) {
    this.ui = ui;
    items = new ArrayList<>(ui.app.entries);
  }

  void setEntries(List<Library.Entry> entries) {
    items = new ArrayList<>(entries);
  }

  void refreshVisibleRows(AbsListView list) {
    if (list == null) return;
    // Covers, titles, progress and selection do not change the dataset. Updating
    // their bound views preserves ListView's pending pointer click and focus.
    int first = list.getFirstVisiblePosition();
    for (int i = 0; i < list.getChildCount(); i++) {
      View child = list.getChildAt(i);
      if (entry(first + i) != null && child.getTag(R.id.book_row_holder) != null)
        getView(first + i, child, list);
    }
  }

  Library.Entry entry(int position) {
    return position >= 0 && position < items.size() ? items.get(position) : null;
  }

  @Override
  public int getCount() {
    return items.size();
  }

  @Override
  public Object getItem(int position) {
    return entry(position);
  }

  @Override
  public long getItemId(int position) {
    Library.Entry entry = entry(position);
    return entry == null ? AdapterView.INVALID_ROW_ID : entry.stableId;
  }

  @Override
  public boolean hasStableIds() {
    return true;
  }

  @Override
  public View getView(int position, View recycled, ViewGroup parent) {
    Library.Entry entry = entry(position);
    if (entry == null) {
      View empty = new View(ui.activity);
      empty.setEnabled(false);
      empty.setLayoutParams(new AbsListView.LayoutParams(-1, 0));
      return empty;
    }
    ui.app.requestCover(entry);
    if (parent instanceof CoverGrid) {
      CoverTile tile = recycled instanceof CoverTile
          ? (CoverTile) recycled : new CoverTile(ui.activity, ui.app);
      int height = ((CoverGrid) parent).tileHeight;
      if (tile.getLayoutParams() == null || tile.getLayoutParams().height != height)
        tile.setLayoutParams(new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height));
      tile.bind(entry);
      return tile;
    }
    Holder holder = recycled == null ? null : (Holder) recycled.getTag(R.id.book_row_holder);
    if (holder == null) holder = new Holder();
    holder.root.setTag(entry);
    holder.root.setActivated(ui.app.selected != null && ui.app.selected.uri.equals(entry.uri));
    holder.title.setText(ui.app.displayTitle(entry));
    holder.author.setText(
        entry.folder
            ? "Collection"
            : !entry.error.isEmpty()
                ? "Unreadable document · open for details"
                : entry.author.isEmpty() ? DocumentFormat.of(entry.name).name() : entry.author);
    int percent = entry.folder ? 0 : ui.app.prefs.getInt(ui.app.key(entry.uri) + "percent", 0);
    holder.progress.setVisibility(percent > 0 ? View.VISIBLE : View.GONE);
    holder.progress.setText(percent + "%");
    holder.progress.setContentDescription(percent + "% read");
    String symbol =
        entry.folder ? ui.app.collectionIcon(entry.uri) : entry.cover == null ? "book" : "";
    if (holder.bitmap != entry.cover || !holder.symbol.equals(symbol)) {
      holder.bitmap = entry.cover;
      holder.symbol = symbol;
      if (symbol.isEmpty()) holder.art.setImageBitmap(entry.cover);
      else
        holder.art.setImageDrawable(CollectionIcons.icon(ui.activity, symbol, ui.app.libraryTheme(), ui.dp(32)));
    }
    holder.art.setContentDescription(
        entry.folder
            ? CollectionIcons.find(symbol).name + " collection icon"
            : "Book cover");
    return holder.root;
  }

  private final class Holder {
    final LinearLayout root = ui.row();
    final ImageView art = new ImageView(ui.activity);
    final TextView title = ui.text("", 15, ui.ink());
    final TextView author = ui.text("", 11, ui.muted());
    final TextView progress = ui.text("", 10, ui.accent());
    Bitmap bitmap;
    String symbol = "?";

    Holder() {
      root.setPadding(ui.dp(8), ui.dp(4), ui.dp(9), ui.dp(4));
      root.setMinimumHeight(ui.dp(52));
      root.setBackground(ui.controlBackground());
      art.setScaleType(ImageView.ScaleType.FIT_CENTER);
      root.addView(art, new LinearLayout.LayoutParams(ui.dp(32), ui.dp(42)));
      LinearLayout labels = ui.column();
      labels.setPadding(ui.dp(9), 0, ui.dp(6), 0);
      title.setSingleLine(true);
      title.setEllipsize(android.text.TextUtils.TruncateAt.END);
      title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
      author.setMaxLines(1);
      author.setEllipsize(android.text.TextUtils.TruncateAt.END);
      labels.addView(title);
      labels.addView(author);
      root.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
      root.addView(progress, new LinearLayout.LayoutParams(-2, -2));
      root.setTag(R.id.book_row_holder, this);
    }
  }
}
