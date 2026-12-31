package io.duoreader;

import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import io.duoreader.ReadingScreens.Other;
import java.util.ArrayList;
import org.json.*;

/** Formats only visible rows. Reordering annotations here never changes their saved identities. */
final class IndexAdapter extends BaseAdapter {
  private final ReaderApp app;
  private final ReadingIndex view;
  private final ArrayList<JSONObject> saved = new ArrayList<>();
  private JSONArray marks;
  private int markCount, count;
  private Epub book;
  Library.Entry document;
  boolean comic;
  Other kind;
  int current = -1;

  IndexAdapter(ReaderApp app, ReadingIndex view) {
    this.app = app;
    this.view = view;
  }

  boolean update() {
    comic = app.mode.equals("comic");
    Other choice = app.otherScreen.forDocument(comic);
    boolean reload = document != app.current || kind != choice || book != app.book
        || choice != Other.CONTENTS && (marks != app.marks || markCount != app.marks.length());
    if (reload) {
      document = app.current;
      book = app.book;
      kind = choice;
      marks = app.marks;
      markCount = marks.length();
      saved.clear();
      if (kind == Other.CONTENTS) {
        count = comic ? app.comics.pageCount() : book.toc.size();
      } else {
        for (int i = 0; i < markCount; i++) {
          JSONObject m = marks.optJSONObject(i);
          if (m == null) continue;
          int chapter = m.optInt("chapter", -1), start = m.optInt("start", -1);
          if (chapter < 0 || start < 0) continue;
          if (comic ? chapter != 0 || start >= app.comics.pageCount()
                    : chapter >= book.chapters.size()) continue;
          String type = m.optString("kind");
          if (kind == Other.BOOKMARKS ? type.equals("bookmark")
              : type.equals("highlight") || type.equals("note")) saved.add(m);
        }
        saved.sort((a, b) -> {
          int result = Integer.compare(a.optInt("chapter"), b.optInt("chapter"));
          return result != 0 ? result : Integer.compare(a.optInt("start"), b.optInt("start"));
        });
        count = saved.size();
      }
    }
    current = currentRow();
    return reload;
  }

  private int currentRow() {
    if (kind == Other.CONTENTS) {
      if (comic) return app.comics.index();
      int previous = -1, best = -1;
      for (int i = 0; i < count; i++) {
        Epub.Toc item = book.toc.get(i);
        if (item.chapter > app.position.chapter) break;
        if (item.chapter < app.position.chapter) previous = i;
        else if (item.resolvedOffset > best && item.resolvedOffset <= app.position.offset) {
          best = item.resolvedOffset;
          previous = i;
        } else if (best < 0 && (previous < 0 || book.toc.get(previous).chapter < item.chapter))
          previous = i;
      }
      return previous;
    }
    int chapter = comic ? 0 : app.position.chapter;
    int offset = comic ? app.comics.index() : app.position.offset;
    for (int i = 0; i < count; i++) {
      JSONObject m = saved.get(i);
      if (m.optInt("chapter") != chapter) continue;
      int start = m.optInt("start");
      if (start == offset || !comic && start > offset && app.firstPage() != null
          && start - offset < app.firstPage().text.length()) return i;
    }
    return -1;
  }

  void open(int row) {
    if (comic) {
      app.comics.jumpToPage(kind == Other.CONTENTS ? row : saved.get(row).optInt("start"));
    } else if (kind == Other.CONTENTS) {
      Epub.Toc item = book.toc.get(row);
      app.jumpFromIndex(item.chapter, 0, item);
    } else {
      JSONObject mark = saved.get(row);
      app.jumpFromIndex(mark.optInt("chapter"), mark.optInt("start"), null);
    }
  }

  @Override public int getCount() { return count; }
  @Override public long getItemId(int row) { return row; }
  @Override public Object getItem(int row) {
    if (kind != Other.CONTENTS) return saved.get(row);
    return comic ? row : book.toc.get(row);
  }

  @Override public View getView(int row, View recycled, ViewGroup parent) {
    Row line = recycled == null ? new Row() : (Row) recycled;
    boolean focused = view.focused(row), active = row == current;
    int ink = focused ? app.pageColor() : app.ink();
    line.title.setTextColor(ink);
    line.caption.setTextColor(ink);
    line.title.setTypeface(Typeface.DEFAULT, active || focused ? Typeface.BOLD : Typeface.NORMAL);
    line.caption.setVisibility(View.GONE);
    line.badge.setTextColor(ink);
    line.badge.setText("");
    line.badge.setCompoundDrawables(null, null, null, null);
    if (kind == Other.CONTENTS) {
      if (comic) {
        line.title.setText("Page " + (row + 1));
        line.icon("open", ink);
      } else {
        Epub.Toc item = book.toc.get(row);
        line.badge.setText(Integer.toString(row + 1));
        line.title.setText(item.label.isEmpty() ? book.chapters.get(item.chapter).title : item.label);
      }
    } else {
      JSONObject mark = saved.get(row);
      boolean bookmark = kind == Other.BOOKMARKS;
      String note = ReaderApp.snippet(mark.optString("note"), 0, 120);
      String quote = ReaderApp.snippet(mark.optString("quote"), 0, 180);
      line.icon(bookmark ? "bookmark" : !note.isEmpty() ? "note" : "highlight", ink);
      if (comic) line.title.setText("Page " + (mark.optInt("start") + 1));
      else {
        String section = book.chapters.get(mark.optInt("chapter")).title;
        line.caption.setText(section + (note.isEmpty() ? "" : "  ·  " + note));
        line.caption.setVisibility(View.VISIBLE);
        line.title.setText(quote.isEmpty() ? section : quote);
      }
    }
    int stripe = active ? ink : Color.TRANSPARENT;
    if (kind == Other.HIGHLIGHTS)
      stripe = saved.get(row).optInt("color", ReaderApp.HIGHLIGHT_COLORS[0]);
    line.stripe.setBackgroundColor(stripe);
    StateListDrawable background = new StateListDrawable();
    background.addState(new int[]{android.R.attr.state_pressed}, new ColorDrawable(view.tint(55)));
    background.addState(new int[]{}, new ColorDrawable(focused ? app.ink()
        : active ? view.tint(26) : Color.TRANSPARENT));
    line.setBackground(background);
    return line;
  }

  private final class Row extends LinearLayout {
    final View stripe;
    final TextView badge, title, caption;

    Row() {
      super(view.getContext());
      setGravity(Gravity.CENTER_VERTICAL);
      setMinimumHeight(view.dp(50));
      setPadding(view.dp(10), view.dp(8), view.dp(18), view.dp(8));
      stripe = new View(getContext());
      addView(stripe, new LayoutParams(view.dp(4), view.dp(26)));
      badge = new TextView(getContext());
      badge.setGravity(Gravity.CENTER);
      badge.setTextSize(13);
      addView(badge, new LayoutParams(view.dp(46), -2));
      LinearLayout text = new LinearLayout(getContext());
      text.setOrientation(VERTICAL);
      caption = new TextView(getContext());
      caption.setTextSize(12);
      caption.setSingleLine();
      caption.setEllipsize(TextUtils.TruncateAt.END);
      caption.setAlpha(.75f);
      text.addView(caption);
      title = new TextView(getContext());
      title.setTextSize(16);
      title.setMaxLines(2);
      title.setEllipsize(TextUtils.TruncateAt.END);
      text.addView(title);
      addView(text, new LayoutParams(0, -2, 1));
    }

    void icon(String symbol, int color) {
      badge.setCompoundDrawables(null, ReaderIcons.icon(symbol, color, view.dp(19)), null, null);
    }
  }
}
