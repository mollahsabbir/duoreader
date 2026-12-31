package io.duoreader;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.os.SystemClock;
import android.view.*;
import java.io.File;

public final class SingleScreenTests extends FeatureTest {
  private void open(File file, String mode) throws Exception {
    ui(() -> app.open(new Library.Entry(Uri.fromFile(file).toString(), file.getName(), false)));
    until(() -> !app.busy && mode.equals(app.mode), "open " + file.getName());
  }

  private void layout(ReadingScreens screens, ReadingScreens.Other other) {
    ui(() -> app.applyLayout(screens, other, true, true, 90));
  }

  private View option(String text) {
    return app.controls.findButton(app.controls.dialogSurface, text);
  }

  private void choose(String text) {
    ui(() -> option(text).performClick());
  }

  private void visualOptions() throws Exception {
    layout(ReadingScreens.BOTH, ReadingScreens.Other.BLACK);
    ui(() -> app.controls.preferences());
    choose("Covers");
    check("Preferences can switch to cover view", app.coverGrid && option("Covers").isSelected());
    choose("List");
    capture(app.controls.dialogSurface, "layout-preferences");
    choose("Screen layout");
    check("Dual-screen choices hide companion options",
        option("One page").isShown() && !option("Other app").isShown());
    capture(app.controls.dialogSurface, "layout-both");
    choose("Large only");
    check("Replace the excerpt with three navigation choices", option("Passage") == null
        && option("Contents").isShown() && option("Bookmarks").isShown() && option("Highlights").isShown());
    choose("Bookmarks");
    check("Only one other-screen choice is selected across rows",
        option("Bookmarks").isSelected() && !option("Black screen").isSelected());
    choose("Other app");
    check("Single screen choices hide spread settings and wait for Apply",
        !option("One page").isShown() && !option("Same page shape").isShown()
            && option("Other app").isSelected() && !option("Bookmarks").isSelected()
            && app.screens == ReadingScreens.BOTH);
    capture(app.controls.dialogSurface, "layout-single");
    choose("Cancel");
    check("Cancelling leaves the reader unchanged",
        app.screens == ReadingScreens.BOTH && app.otherScreen == ReadingScreens.Other.BLACK);
    ui(() -> app.controls.screenLayout());
    choose("Small only");
    choose("Book cover");
    choose("0°");
    choose("Apply");
    until(() -> app.controls.root.getRotation() == 0, "applied rotation");
    check("Saved screen settings leave both library screens active",
        app.screens == ReadingScreens.SMALL && visible(app.top) && visible(app.bottom)
            && app.prefs.getString("otherScreen", "").equals("COVER"));
    ui(() -> app.controls.screenLayout());
    capture(app.controls.dialogSurface, "layout-landscape");
    choose("Cancel");
    layout(ReadingScreens.BOTH, ReadingScreens.Other.BLACK);
  }

  private void key(int key) {
    ui(() -> app.controls.routeControllerKey(new KeyEvent(KeyEvent.ACTION_DOWN, key)));
  }

  private void swipe(View view) {
    ui(() -> {
      long start = SystemClock.uptimeMillis();
      for (int i = 0; i < 3; i++) {
        MotionEvent motion = MotionEvent.obtain(start, start + i * 70,
            i == 0 ? MotionEvent.ACTION_DOWN : i == 1 ? MotionEvent.ACTION_MOVE : MotionEvent.ACTION_UP,
            view.getWidth() * (.82f - .31f * i), view.getHeight() * .5f, 0);
        view.dispatchTouchEvent(motion);
        motion.recycle();
      }
    });
  }

  private boolean black(View view) {
    Bitmap bitmap = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888);
    try {
      ui(() -> {
        Canvas c = new Canvas(bitmap);
        c.scale(40f / view.getWidth(), 40f / view.getHeight());
        view.draw(c);
      });
      for (int i = 0; i < 40; i++)
        for (int j = 0; j < 40; j++)
          if (bitmap.getPixel(i, j) != Color.BLACK) return false;
      return true;
    } finally {
      bitmap.recycle();
    }
  }

  private boolean visible(Activity activity) {
    return activity != null && activity.getWindow().getDecorView().getWindowVisibility() == View.VISIBLE;
  }

  private void libraryLayouts() throws Exception {
    String root = app.root, folder = app.folder;
    java.util.ArrayDeque<String> parents = new java.util.ArrayDeque<>(app.folders);
    File fixtures = TestBooks.prepare(app);
    try {
      ui(() -> {
        app.setRoot(Uri.fromFile(fixtures).toString());
        app.setCoverGrid(true);
      });
      until(() -> !app.loadingFolder && app.entries.size() >= 2, "test shelf");
      for (ReadingScreens screens : new ReadingScreens[]{ReadingScreens.LARGE, ReadingScreens.SMALL}) {
        boolean large = screens == ReadingScreens.LARGE;
        layout(screens, ReadingScreens.Other.BLACK);
        until(() -> app.controls.list != null && app.controls.list.isShown()
            && app.controls.list.getChildCount() >= 2, "active cover grid");
        View spare = large ? app.bottom.ui.root : app.top.pageHost;
        check("Only the chosen screen browses covers on " + screens,
            app.controls.activity == (large ? app.top : app.bottom) && black(spare));
        layout(screens, ReadingScreens.Other.COVER);
        check("A live preview follows the selected tile on " + screens, !black(spare));
        key(KeyEvent.KEYCODE_BUTTON_START);
        check("The library menu follows the browser on " + screens,
            option("Import files…") != null
                && app.controls.dialog.getContext().getDisplay().getDisplayId()
                    == app.controls.activity.getDisplay().getDisplayId());
        ui(() -> app.controls.dialog.dismiss());
        layout(screens, ReadingScreens.Other.BLACK);
        until(() -> !app.busy && app.controls.list.getChildCount() >= 2, "grid after menu");
        int index = app.selectedIndex() == 0 ? 1 : 0;
        Library.Entry chosen = app.entries.get(index);
        ui(() -> {
          android.widget.AbsListView grid = app.controls.list;
          grid.performItemClick(grid.getChildAt(index - grid.getFirstVisiblePosition()),
              index, chosen.stableId);
        });
        until(() -> !app.busy && app.readingDocument(), "one tap opens a book without a preview");
        check("No second tap is needed when there is no preview on " + screens,
            app.current.uri.equals(chosen.uri) && black(spare));
        ui(app::library);
        until(() -> !app.loadingFolder && app.controls.list != null, "return to shelf");
        check("Library remains on the chosen display after reading on " + screens,
            app.controls.activity == (large ? app.top : app.bottom) && black(spare));
      }
    } finally {
      ui(() -> {
        app.setRoot(root);
        app.folders.addAll(parents);
        app.loadFolder(folder);
        app.setCoverGrid(false);
      });
      layout(ReadingScreens.BOTH, ReadingScreens.Other.BLACK);
      until(() -> !app.loadingFolder, "restored test library");
    }
  }

  private void multitask(ReadingScreens screens) throws Exception {
    ReaderApp.Location anchor = app.position;
    boolean large = screens == ReadingScreens.LARGE;
    layout(screens, ReadingScreens.Other.APPS);
    until(() -> visible(app.top) == large && visible(app.bottom) != large, "free the opposite display");
    Activity active = large ? app.top : app.bottom;
    int free = (large ? app.bottom : app.top).getDisplay().getDisplayId();
    check("Controls stay accessible when multitasking on " + screens,
        app.controls.activity == active && app.position.equals(anchor));
    getContext().startActivity(new Intent(getContext(), large ? BackdropSecondary.class : BackdropPrimary.class)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        ActivityOptions.makeBasic().setLaunchDisplayId(free).toBundle());
    SystemClock.sleep(750);
    check("Another app leaves the reader visible on " + screens, visible(active)
        && !app.pairedTasks.minimized && visible(app.top) == large && visible(app.bottom) != large);
    key(KeyEvent.KEYCODE_BUTTON_START);
    until(() -> app.controls.dialog != null && app.controls.dialog.isShowing(), "menu on active display");
    choose("Screen layout");
    check("Layout can be restored from the active screen", option("Both screens").isShown());
    choose("Cancel");
    ui(() -> app.controls.search());
    until(() -> app.controls.dialog != null && app.controls.dialog.isShowing(), "search keyboard");
    check("Search stays on the available display", app.controls.dialog.getContext().getDisplay()
        .getDisplayId() == active.getDisplay().getDisplayId());
    ui(() -> app.controls.dialog.dismiss());
    key(KeyEvent.KEYCODE_BUTTON_R1);
    until(() -> !app.turns.active && !anchor.equals(app.position), "read alongside another app");
    check("Reading stays on the selected screen", visible(app.top) == large && visible(app.bottom) != large);
    ReaderApp.Location reading = app.position;
    ui(app::library);
    until(() -> !app.loadingFolder && app.controls.list != null, "single-screen library");
    SystemClock.sleep(420);
    check("Library leaves the other app alone on " + screens, app.controls.activity == active
        && visible(app.top) == large && visible(app.bottom) != large);
    ui(app::resume);
    until(() -> app.mode.equals("reading") && !app.busy, "resume in place");
    check("Resume keeps both the app and the reading anchor on " + screens,
        app.position.equals(reading) && visible(app.top) == large && visible(app.bottom) != large);
  }

  private void tapRow(int row) throws Exception {
    until(() -> app.readingIndex != null && app.readingIndex.list.getChildCount() > 0, "index rows");
    ui(() -> {
      android.widget.ListView list = app.readingIndex.list;
      list.performItemClick(list.getChildAt(row - list.getFirstVisiblePosition()), row, row);
    });
  }

  private void tapTab(ReadingScreens.Other kind) {
    ui(() -> app.readingIndex.findViewWithTag(kind).performClick());
  }

  private void index(ReadingScreens screens) throws Exception {
    ReaderApp.Location start = app.position;
    org.json.JSONArray original = app.marks;
    ui(() -> {
      app.marks = new org.json.JSONArray();
      app.annotationsChanged();
    });
    try {
      layout(screens, ReadingScreens.Other.CONTENTS);
      until(() -> app.readingIndex != null && app.readingIndex.list.getChildCount() > 0, "contents");
      ReadingIndex panel = app.readingIndex;
      check("Contents on the spare display " + screens, panel.list.getCount() == app.book.toc.size()
          && panel.getContext() == (screens == ReadingScreens.LARGE ? app.bottom : app.top)
          && app.position.equals(start));
      capture(panel, "contents-" + screens);
      tapRow(2);
      until(() -> app.position.chapter == 1 && app.position.offset > 0, "Contents fragment");
      check("Contents opens the specific heading inside a chapter",
          app.firstPage().text.toString().trim().startsWith("The bridge")
              && ((IndexAdapter) panel.list.getAdapter()).current == 2);
      tapRow(1);
      until(() -> app.position.chapter == 1 && app.position.offset == 0, "jump to second chapter");
      tapTab(ReadingScreens.Other.BOOKMARKS);
      check("Empty bookmarks preserve the page", !panel.list.isShown() && app.position.chapter == 1);
      key(KeyEvent.KEYCODE_BUTTON_Y);
      check("Live bookmark addition", panel.list.getCount() == 1 && app.position.chapter == 1);
      ui(() -> app.jump(start));
      key(KeyEvent.KEYCODE_BUTTON_Y);
      check("Bookmarks follow reading order", panel.list.getCount() == 2
          && ((org.json.JSONObject) panel.list.getItemAtPosition(0)).optInt("chapter") == 0);
      tapRow(1);
      until(() -> app.position.chapter == 1, "open bookmark");
      key(KeyEvent.KEYCODE_BUTTON_Y);
      check("Live bookmark removal", panel.list.getCount() == 1);
      tapTab(ReadingScreens.Other.HIGHLIGHTS);
      check("Bookmarks stay out of highlights", !panel.list.isShown());
      ui(() -> {
        app.addMark("highlight", new ReaderApp.Location(0, 8), 23, "", TestBooks.PHRASE);
        app.addMark("note", new ReaderApp.Location(1, 10), 19, "Follow this trail",
            "The river", ReaderApp.HIGHLIGHT_COLORS[2]);
      });
      until(() -> panel.list.getChildCount() == 2, "highlight and note");
      check("Highlight tab persists", app.prefs.getString("otherScreen", "").equals("HIGHLIGHTS"));
      capture(panel, "highlights-" + screens);
      tapRow(0);
      until(() -> app.position.equals(new ReaderApp.Location(0, 8)), "open exact highlight");
      key(KeyEvent.KEYCODE_BUTTON_START);
      choose("Browse other screen");
      key(KeyEvent.KEYCODE_DPAD_DOWN);
      key(KeyEvent.KEYCODE_BUTTON_A);
      until(() -> app.position.equals(new ReaderApp.Location(1, 10)), "controller opens note");
      key(KeyEvent.KEYCODE_BUTTON_START);
      choose("Browse other screen");
      key(KeyEvent.KEYCODE_DPAD_LEFT);
      key(KeyEvent.KEYCODE_BUTTON_B);
      check("D-pad changes tabs and B returns to reading", app.mode.equals("reading")
          && app.otherScreen == ReadingScreens.Other.BOOKMARKS && panel.list.getCount() == 1
          && app.position.equals(new ReaderApp.Location(1, 10)));
      tapTab(ReadingScreens.Other.CONTENTS);
      ui(() -> app.jumpFromIndex(90, 0, null));
      until(() -> app.position.chapter == 90, "jump across long contents");
      for (int angle : new int[] {0, 90, 180, 270}) {
        ui(() -> app.applyLayout(screens, ReadingScreens.Other.CONTENTS, true, true, angle));
        until(() -> panel.list.getFirstVisiblePosition() <= 91 && panel.list.getLastVisiblePosition() >= 91,
            "current heading visible at " + angle);
        check("Rotating the navigation list keeps the current section at " + angle,
            app.position.chapter == 90 && panel.list.getChildCount() > 0);
      }
      ui(() -> {
        app.jumpFromIndex(12, 0, app.book.toc.get(13));
        app.applyLayout(screens, ReadingScreens.Other.BLACK, true, true, 90);
      });
      app.worker.submit(() -> {}).get();
      waitForIdleSync();
      check("Changing layout cancels a pending jump", app.readingIndex == null
          && app.position.equals(new ReaderApp.Location(90, 0)));
    } finally {
      ui(() -> {
        app.marks = original;
        app.annotationsChanged();
        app.jump(start);
      });
    }
  }

  private void epub() throws Exception {
    open(TestBooks.create(app), "reading");
    ui(() -> app.jump(new ReaderApp.Location(0, 0)));
    for (ReadingScreens screens : new ReadingScreens[]{ReadingScreens.LARGE, ReadingScreens.SMALL}) {
      boolean large = screens == ReadingScreens.LARGE;
      ReaderApp.Location start = app.position;
      layout(screens, ReadingScreens.Other.BLACK);
      ui(() -> app.controls.hideControls());
      until(() -> large ? app.top.paper.getWidth() == app.top.pageHost.getWidth()
          && app.top.paper.getHeight() == app.top.pageHost.getHeight()
          : app.controls.paper != null && app.controls.paper.isLaidOut(), "full active viewport");
      PaperView page = large ? app.top.paper : app.controls.paper;
      View idle = large ? app.bottom.ui.root : app.top.pageHost;
      check("Only one EPUB page, with a black companion on " + screens,
          (app.topPage != null) == large && (app.bottomPage != null) != large && black(idle));
      check("Preserves anchor and dual preferences on " + screens, page.currentPage().start.equals(start)
          && app.stackedReading && app.matchScreens && !app.stacked()
          && app.prefs.getString("readingScreens", "").equals(screens.name()));
      ReaderApp.Location next = page.currentPage().next;
      swipe(page);
      until(() -> !app.turns.active && app.position.equals(next), "one page swipe " + screens);
      check("Next page starts at the last visible character", page.currentPage().start.equals(next));
      key(KeyEvent.KEYCODE_BUTTON_L1);
      until(() -> !app.turns.active && app.position.equals(start), "reverse on " + screens);
      ui(page::performClick);
      check("The active page opens controls on " + screens, app.controls.controlsVisible);
      ui(() -> app.controls.hideControls());
      int count = app.marks.length();
      key(KeyEvent.KEYCODE_BUTTON_Y);
      check("Bookmark shortcut uses the visible page", app.marks.length() != count);
      key(KeyEvent.KEYCODE_BUTTON_Y);
      layout(screens, ReadingScreens.Other.COVER);
      until(() -> app.current.heroCover != null, "full cover");
      ui(() -> app.controls.hideFeedback());
      check("Cover appears without changing position", !black(idle) && app.position.equals(start));
      index(screens);
    }
    multitask(ReadingScreens.LARGE);
    multitask(ReadingScreens.SMALL);
    ui(app::library);
    until(() -> !app.loadingFolder && app.controls.list != null, "library after multitasking");
    layout(ReadingScreens.BOTH, ReadingScreens.Other.BLACK);
    until(() -> visible(app.top) && visible(app.bottom), "restore both library screens");
    check("Choosing both screens restores the paired library", app.controls == app.bottom.ui);
    ui(app::resume);
    until(() -> app.topPage != null && app.bottomPage != null, "resumed spread");
    check("Restoring a spread does not lose the reading location",
        app.topPage.start.equals(app.position) && app.bottomPage.start.equals(app.topPage.next));
  }

  private void comic() throws Exception {
    File file = TestComics.rar4(app);
    app.prefs.edit().putInt(app.key(Uri.fromFile(file).toString()) + "comicPage", 0).commit();
    open(file, "comic");
    for (ReadingScreens screens : new ReadingScreens[]{ReadingScreens.LARGE, ReadingScreens.SMALL}) {
      boolean lower = screens == ReadingScreens.SMALL;
      layout(screens, ReadingScreens.Other.COVER);
      until(() -> app.comics.page(lower) != null && app.current.heroCover != null, "single comic and cover");
      check("One scan and the correct page number on " + screens,
          app.comics.page(!lower) == null && app.comics.label(!lower).isEmpty()
              && app.comics.label(lower).equals("1 / 4"));
      View page = lower ? app.controls.root.getChildAt(0) : app.comics.primary(app.top);
      swipe(page);
      until(() -> app.comics.index() == 1 && app.comics.page(lower) != null, "comic swipe");
      check("Swipe advances one scan", app.comics.label(lower).equals("2 / 4"));
      key(KeyEvent.KEYCODE_BUTTON_L1);
      until(() -> app.comics.index() == 0 && app.comics.page(lower) != null, "comic back");
    }
    layout(ReadingScreens.SMALL, ReadingScreens.Other.HIGHLIGHTS);
    until(() -> app.readingIndex != null && app.readingIndex.list.getCount() == 4, "comic pages");
    check("Comics show Pages without losing the EPUB preference",
        app.otherScreen == ReadingScreens.Other.HIGHLIGHTS
            && app.readingIndex.findViewWithTag(ReadingScreens.Other.HIGHLIGHTS) == null);
    tapRow(1);
    until(() -> app.comics.index() == 1, "comic jump");
    key(KeyEvent.KEYCODE_BUTTON_START);
    choose("Bookmark page 2");
    tapTab(ReadingScreens.Other.BOOKMARKS);
    check("Comic bookmark is live", app.readingIndex.list.getCount() == 1);
    ui(app::library);
    until(() -> !app.loadingFolder && app.readingIndex == null, "library clears the page list");
    open(file, "comic");
    until(() -> app.readingIndex != null && app.readingIndex.list.getCount() == 1, "restored comic bookmark");
    key(KeyEvent.KEYCODE_BUTTON_R1);
    tapRow(0);
    check("Reopened comic jumps back to its saved page", app.comics.index() == 1);
    key(KeyEvent.KEYCODE_BUTTON_START);
    choose("Remove bookmark · page 2");
    check("Comic bookmarks can be removed", app.readingIndex.list.getCount() == 0);
    key(KeyEvent.KEYCODE_BUTTON_R1);
    check("Penultimate scan is not finished in single-screen mode", app.progressPercent() < 100);
    key(KeyEvent.KEYCODE_BUTTON_R1);
    until(() -> app.comics.page(true) != null, "last page");
    check("Last visible scan completes the comic", app.comics.label(true).equals("4 / 4")
        && app.progressPercent() == 100 && app.prefs.getInt(app.bookKey() + "comicPage", -1) == 3);
    layout(ReadingScreens.BOTH, ReadingScreens.Other.BLACK);
    until(() -> app.comics.page(false) != null, "comic back on large screen");
    check("Switching displays keeps the last scan", app.comics.label(false).equals("4 / 4")
        && app.comics.page(true) == null);
    layout(ReadingScreens.LARGE, ReadingScreens.Other.APPS);
    until(() -> visible(app.top) && !visible(app.bottom), "comic multitasking");
    key(KeyEvent.KEYCODE_BUTTON_X);
    choose("Screen layout");
    check("Comics offer Pages and Bookmarks without text options",
        option("Book cover").isShown() && option("Pages").isShown() && option("Bookmarks").isShown()
            && option("Passage") == null && option("Highlights") == null);
    choose("Both screens");
    choose("Apply");
    until(() -> visible(app.top) && visible(app.bottom), "comic spread restored from active menu");
    check("Returning to both screens preserves the last comic page",
        app.comics.index() == 3 && app.controls == app.bottom.ui);
  }

  void exercise() throws Exception {
    ReadingScreens pages = app.screens;
    ReadingScreens.Other other = app.otherScreen;
    boolean match = app.matchScreens, stacked = app.stackedReading, grid = app.coverGrid;
    int rotation = app.rotation;
    try {
      check("Legacy passage opens Contents",
          ReadingScreens.Other.stored("PASSAGE") == ReadingScreens.Other.CONTENTS);
      check("Unknown layout settings fall back safely",
          ReadingScreens.stored("unknown") == ReadingScreens.BOTH
              && ReadingScreens.Other.stored("unknown") == ReadingScreens.Other.BLACK);
      ui(app::library);
      until(() -> !app.loadingFolder, "library");
      visualOptions();
      libraryLayouts();
      epub();
      comic();
    } finally {
      ui(() -> {
        app.library();
        app.setCoverGrid(grid);
        app.applyLayout(pages, other, match, stacked, rotation);
      });
    }
  }
}
