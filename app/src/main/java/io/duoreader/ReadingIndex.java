package io.duoreader;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import io.duoreader.ReadingScreens.Other;

/** A touchable index on the spare display. Only explicit browsing takes over reading keys. */
final class ReadingIndex extends LinearLayout {
  private static final Other[] TABS = {Other.CONTENTS, Other.BOOKMARKS, Other.HIGHLIGHTS};
  private final ReaderApp app;
  private final LinearLayout tabs;
  private final TextView empty, hint;
  final ListView list;
  private final IndexAdapter entries;
  private boolean browsing;
  private int cursor, paper = -1, activeTab;

  ReadingIndex(Context context, ReaderApp app) {
    super(context);
    this.app = app;
    setOrientation(VERTICAL);
    tabs = new LinearLayout(context);
    addView(tabs, new LayoutParams(-1, dp(60)));
    list = new ListView(context);
    list.setFocusable(false);
    list.setSelector(new ColorDrawable(Color.TRANSPARENT));
    list.setDividerHeight(0);
    list.setVerticalScrollBarEnabled(true);
    entries = new IndexAdapter(app, this);
    list.setAdapter(entries);
    list.setOnItemClickListener((parent, row, index, id) -> open(index));
    addView(list, new LayoutParams(-1, 0, 1));
    empty = new TextView(context);
    empty.setGravity(Gravity.CENTER);
    empty.setPadding(dp(24), dp(12), dp(24), dp(12));
    empty.setTextSize(16);
    addView(empty, new LayoutParams(-1, 0, 1));
    list.setEmptyView(empty);
    hint = new TextView(context);
    hint.setGravity(Gravity.CENTER);
    hint.setTextSize(12);
    hint.setText("← →  Switch list     ↑ ↓  Move     A  Open     B  Back");
    hint.setVisibility(GONE);
    addView(hint, new LayoutParams(-1, dp(35)));
  }

  int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  @Override protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    app.readingIndex = this;
  }

  @Override protected void onDetachedFromWindow() {
    if (app.readingIndex == this) app.readingIndex = null;
    super.onDetachedFromWindow();
  }

  private boolean available() {
    return app.readingIndex == this && !app.busy && !app.closing && app.controls != null
        && app.readingDocument() && app.current == entries.document
        && (app.controls.dialog == null || !app.controls.dialog.isShowing());
  }

  private void switchTo(Other tab) {
    if (!available()) return;
    app.cancelIndexJump();
    if (tab != entries.kind) {
      app.otherScreen = tab;
      app.prefs.edit().putString("otherScreen", tab.name()).apply();
      refresh();
    } else reveal(entries.current);
  }

  private void buildTabs() {
    tabs.removeAllViews();
    for (Other tab : TABS) {
      if (tab.forDocument(entries.comic) != tab) continue;
      boolean selected = tab == entries.kind;
      if (selected) activeTab = tabs.getChildCount();
      TextView label = new TextView(getContext());
      label.setTag(tab);
      label.setSelected(selected);
      String name = tab.title(entries.comic);
      label.setText(name);
      label.setGravity(Gravity.CENTER);
      label.setTextSize(13);
      label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
      label.setTextColor(app.ink());
      label.setPadding(0, dp(7), 0, dp(7));
      label.setCompoundDrawablePadding(dp(3));
      label.setCompoundDrawables(null,
          ReaderIcons.icon(ReaderIcons.action(name), app.ink(), dp(21)), null, null);
      LinearLayout cell = new LinearLayout(getContext());
      cell.setOrientation(VERTICAL);
      cell.addView(label, new LayoutParams(-1, 0, 1));
      View rule = new View(getContext());
      rule.setBackgroundColor(selected ? app.ink() : tint(34));
      cell.addView(rule, new LayoutParams(-1, dp(selected ? 3 : 1)));
      label.setOnClickListener(v -> switchTo(tab));
      tabs.addView(cell, new LayoutParams(0, -1, 1));
    }
    if (entries.kind == Other.HIGHLIGHTS)
      empty.setText("No highlights yet\n\nHold a word and choose a highlight color or add a note.");
    else if (entries.kind == Other.BOOKMARKS)
      empty.setText("No bookmarks yet\n\n" + (entries.comic
          ? "Choose Bookmark page in the comic menu."
          : "Tap the bookmark corner on the reading page to save your place."));
    else empty.setText("No entries in this book");
    empty.setTextColor(app.ink());
    hint.setTextColor(app.ink());
    hint.setBackgroundColor(tint(26));
    setBackgroundColor(app.pageColor());
  }

  int tint(int alpha) {
    return (app.ink() & 0xffffff) | (alpha << 24);
  }

  void refresh() {
    boolean restyle = paper != app.paper;
    paper = app.paper;
    int previous = entries.current;
    boolean reload = entries.update();
    if (reload || restyle) buildTabs();
    boolean follow = reload || !browsing && previous != entries.current;
    if (follow) cursor = Math.max(0, entries.current);
    if (reload || restyle || previous != entries.current) entries.notifyDataSetChanged();
    if (follow) reveal(cursor);
  }

  void annotationsChanged() {
    entries.notifyDataSetChanged();
  }

  private void reveal(int row) {
    if (row < 0 || row >= entries.getCount()) return;
    if (row <= list.getFirstVisiblePosition() || row >= list.getLastVisiblePosition())
      list.setSelectionFromTop(row, Math.max(0, list.getHeight() / 3));
  }

  private void open(int row) {
    if (!available() || row < 0 || row >= entries.getCount()) return;
    leave();
    entries.open(row);
  }

  boolean focused(int row) {
    return browsing && cursor == row;
  }

  void browse() {
    if (!available()) return;
    app.controls.hideControls();
    if (entries.comic) app.comics.closeControls();
    browsing = true;
    hint.setVisibility(VISIBLE);
    cursor = Math.max(0, entries.current);
    reveal(cursor);
    entries.notifyDataSetChanged();
  }

  boolean leave() {
    if (!browsing) return false;
    browsing = false;
    hint.setVisibility(GONE);
    entries.notifyDataSetChanged();
    return true;
  }

  boolean handle(KeyEvent event) {
    if (!browsing || !available()) return false;
    int key = event.getKeyCode();
    switch (key) {
      case KeyEvent.KEYCODE_DPAD_LEFT:
      case KeyEvent.KEYCODE_DPAD_RIGHT:
        if (event.getRepeatCount() == 0) {
          int count = tabs.getChildCount();
          int step = key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1;
          switchTo(TABS[(activeTab + count + step) % count]);
        }
        return true;
      case KeyEvent.KEYCODE_DPAD_UP:
      case KeyEvent.KEYCODE_DPAD_DOWN:
        cursor = Math.max(0, Math.min(entries.getCount() - 1,
            cursor + (key == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1)));
        reveal(cursor);
        entries.notifyDataSetChanged();
        return true;
      case KeyEvent.KEYCODE_BUTTON_A:
      case KeyEvent.KEYCODE_DPAD_CENTER:
      case KeyEvent.KEYCODE_ENTER:
        if (event.getRepeatCount() == 0) open(cursor);
        return true;
      case KeyEvent.KEYCODE_BUTTON_B:
      case KeyEvent.KEYCODE_BACK:
        leave();
        return true;
      default:
        if (key == KeyEvent.KEYCODE_BUTTON_START || app.bindings.contains(key)) leave();
        return false;
    }
  }
}
