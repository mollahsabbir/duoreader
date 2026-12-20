package io.duoreader;

import android.net.Uri;
import android.os.SystemClock;
import android.view.*;
import java.io.File;

public final class StackedReadingTests extends FeatureTest {
  private void open(File file, String mode) throws Exception {
    ui(() -> app.open(new Library.Entry(Uri.fromFile(file).toString(), file.getName(), false)));
    until(() -> !app.busy && app.mode.equals(mode), "open " + file.getName());
    if (mode.equals("reading"))
      until(() -> app.controls.paper != null && app.controls.paper.isLaidOut()
          && app.controls.paper.getWidth() > 0 && app.top.paper.isLaidOut(), "EPUB viewports");
  }

  private void selectMode(boolean stacked) {
    String before = app.stackedReading ? "Stacked" : "Book spread";
    String choice = stacked ? "Stacked  ·  One screen per turn" : "Book spread  ·  Two screens per turn";
    ui(() -> app.controls.findButton(app.controls.dialogSurface, "Page turns  ·  " + before).performClick());
    ui(() -> app.controls.findButton(app.controls.dialogSurface, choice).performClick());
  }

  private void button(int key) {
    ui(() -> {
      app.top.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
      app.top.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
    });
  }

  private void swipe(View view, boolean cancel) {
    ui(() -> {
      long time = SystemClock.uptimeMillis();
      float y = view.getHeight() * .8f;
      for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE,
          cancel ? MotionEvent.ACTION_CANCEL : MotionEvent.ACTION_UP}) {
        MotionEvent event = MotionEvent.obtain(time, time + (long) (view.getHeight() - y),
            action, view.getWidth() * .5f, y, 0);
        view.dispatchTouchEvent(event);
        event.recycle();
        y -= view.getHeight() * .29f;
      }
    });
  }

  private void epub() throws Exception {
    open(TestBooks.create(app), "reading");
    ui(() -> {
      app.allowDifferentFontSizes = true;
      app.upperFontSize = 17;
      app.lowerFontSize = 26;
      app.appearance();
      app.jump(new ReaderApp.Location(0, 0));
      app.controls.readerMenu();
    });
    selectMode(true);
    ReaderApp.Page first = app.topPage, second = app.bottomPage;
    check("Stacked mode is saved and keeps the current passage",
        app.prefs.getBoolean("stackedReading", false) && first.start.offset == 0);
    swipe(app.controls.paper, true);
    until(() -> !app.turns.active, "cancel slide");
    check("Cancelling a stacked drag keeps the original pages", app.position.equals(first.start));
    swipe(app.controls.paper, false);
    until(() -> !app.turns.active && app.position.equals(second.start), "one-screen swipe");
    check("The lower passage moves intact between different type sizes",
        app.topPage.text.toString().equals(second.text.toString()) && app.bottomPage.start.equals(second.next));
    check("Both page layouts fit their own display",
        app.topPage.layout.getHeight() <= app.topHeight && app.bottomPage.layout.getHeight() <= app.bottomHeight);
    button(KeyEvent.KEYCODE_BUTTON_L1);
    until(() -> !app.turns.active && app.position.equals(first.start), "back one screen");
    check("Backward turn restores both passages", app.bottomPage.next.equals(second.next));
    button(KeyEvent.KEYCODE_BUTTON_R1);
    until(() -> !app.turns.active && app.position.equals(second.start), "forward one screen");
    open(TestBooks.create(app), "reading");
    check("Reopening restores the stacked passage", app.position.equals(second.start));
    ReaderApp.Location[] previous = new ReaderApp.Location[1];
    ui(() -> previous[0] = app.turnTarget(-1));
    check("Reverse pagination reconstructs the preceding screen after reopening",
        first.start.equals(previous[0]));
    button(KeyEvent.KEYCODE_BUTTON_L1);
    until(() -> !app.turns.active && app.position.equals(first.start), "reverse from saved offset");
    ui(() -> app.jump(new ReaderApp.Location(app.book.chapters.size() - 2, 0)));
    while (app.bottomPage != null) {
      ReaderApp.Location next = app.bottomPage.start;
      button(KeyEvent.KEYCODE_BUTTON_R1);
      until(() -> !app.turns.active && app.position.equals(next), "next passage at end of book");
    }
    check("Final EPUB page can occupy the upper display", app.end(app.topPage.next) && app.turnTarget(1) == null);
    check("The final EPUB page shows and saves completion",
        app.progressPercent() == 100 && app.prefs.getInt(app.bookKey() + "percent", 0) == 100);
    ui(() -> app.controls.readerMenu());
    selectMode(false);
    ui(() -> app.jump(first.start));
    ReaderApp.Location spreadEnd = app.spreadEnd();
    button(KeyEvent.KEYCODE_BUTTON_R1);
    until(() -> !app.turns.active && app.position.equals(spreadEnd), "book spread");
    check("Book spread still advances by both screens", !app.stackedReading);
  }

  private void comic() throws Exception {
    File comic = TestComics.rar4(app);
    app.prefs.edit().putInt(app.key(Uri.fromFile(comic).toString()) + "comicPage", 0).commit();
    open(comic, "comic");
    until(() -> app.comics.page(true) != null, "two comic pages");
    button(KeyEvent.KEYCODE_BUTTON_X);
    selectMode(true);
    int secondColor = app.comics.page(true).getPixel(0, 0);
    button(KeyEvent.KEYCODE_BUTTON_R1);
    until(() -> app.comics.index() == 1 && app.comics.page(true) != null, "comic button turn");
    check("Comic button moves page two to the upper display",
        app.comics.page(false).getPixel(0, 0) == secondColor && app.comics.label(true).equals("3 / 4"));
    swipe(app.controls.root.getChildAt(0), false);
    until(() -> app.comics.index() == 2 && app.comics.page(true) != null, "vertical comic swipe");
    check("A final comic spread counts the last page on the smaller display",
        app.progressPercent() == 100 && app.prefs.getInt(app.bookKey() + "percent", 0) == 100);
    button(KeyEvent.KEYCODE_BUTTON_R1);
    button(KeyEvent.KEYCODE_BUTTON_R1);
    check("Comic stops on its last page", app.comics.index() == 3 && app.comics.label(true).isEmpty());
    open(comic, "comic");
    check("Comic reopens on its last single page", app.comics.index() == 3);
    button(KeyEvent.KEYCODE_BUTTON_L1);
    check("Backward comic turn moves one page", app.comics.index() == 2);
    button(KeyEvent.KEYCODE_BUTTON_X);
    selectMode(false);
    button(KeyEvent.KEYCODE_BUTTON_L1);
    check("Switching the comic back to spreads restores the two-page step", app.comics.index() == 0);
  }

  void exercise() throws Exception {
    boolean stacked = app.stackedReading, separate = app.allowDifferentFontSizes;
    int upper = app.upperFontSize, lower = app.lowerFontSize;
    try {
      epub();
      comic();
    } finally {
      ui(() -> {
        if (app.controls.dialog != null) app.controls.dialog.dismiss();
        app.library();
        app.allowDifferentFontSizes = separate;
        app.upperFontSize = upper;
        app.lowerFontSize = lower;
        app.stackedReading = stacked;
        app.appearance();
      });
    }
  }
}
