package io.duoreader;

import android.graphics.*;
import android.net.Uri;
import android.os.SystemClock;
import android.view.*;
import java.io.File;

public final class TurnOrientationTests extends FeatureTest {
  private void open(File file, String mode) throws Exception {
    ui(() -> app.open(new Library.Entry(Uri.fromFile(file).toString(), file.getName(), false)));
    until(() -> !app.busy && app.mode.equals(mode), mode);
  }

  private void layout(int angle, boolean stacked) throws Exception {
    ui(() -> app.applyLayout(ReadingScreens.BOTH, ReadingScreens.Other.BLACK, false, stacked, angle));
    until(() -> app.top.pageHost.getRotation() == angle && app.controls.root.getRotation() == angle
        && app.top.pageHost.getWidth() > 0, "rotation " + angle);
    waitForIdleSync();
  }

  private void swipe(View view, boolean vertical, boolean cancel) {
    ui(() -> {
      long start = SystemClock.uptimeMillis();
      for (int i = 0; i < 3; i++) {
        float point = .86f - i * .31f;
        int action = i == 0 ? MotionEvent.ACTION_DOWN : i == 1 ? MotionEvent.ACTION_MOVE
            : cancel ? MotionEvent.ACTION_CANCEL : MotionEvent.ACTION_UP;
        MotionEvent e = MotionEvent.obtain(start, start + 80 * i, action,
            view.getWidth() * (vertical ? .5f : point), view.getHeight() * (vertical ? point : .5f), 0);
        view.dispatchTouchEvent(e);
        e.recycle();
      }
    });
  }

  private void verticalPixels() throws Exception {
    Bitmap front = Bitmap.createBitmap(480, 320, Bitmap.Config.ARGB_8888);
    Bitmap back = Bitmap.createBitmap(480, 320, Bitmap.Config.ARGB_8888);
    Bitmap frame = Bitmap.createBitmap(480, 320, Bitmap.Config.ARGB_8888);
    try {
      Canvas source = new Canvas(front);
      source.drawColor(Color.WHITE);
      Paint ink = new Paint();
      ink.setColor(Color.BLUE);
      source.drawRect(0, 0, 480, 64, ink);
      ink.setColor(Color.RED);
      source.drawRect(0, 256, 480, 320, ink);
      back.eraseColor(Color.GREEN);
      PageCurlRenderer curl = new PageCurlRenderer();
      for (int step : new int[]{1, -1}) {
        curl.draw(new Canvas(frame), front, back, .2f, step, .5f, 0, Color.WHITE, true);
        int flap = frame.getPixel(240, step > 0 ? 208 : 112);
        check("Vertical curl lifts the correct edge " + step,
            (Color.red(flap) - Color.blue(flap)) * step > 25
                && frame.getPixel(240, step > 0 ? 315 : 5) == Color.GREEN
                && frame.getPixel(240, step > 0 ? 5 : 315) == (step > 0 ? Color.BLUE : Color.RED));
      }
    } finally {
      front.recycle();
      back.recycle();
      frame.recycle();
    }
  }

  private void books() throws Exception {
    open(TestBooks.create(app), "reading");
    ReaderApp.Location start = new ReaderApp.Location(1, 0);
    ui(() -> app.jump(start));
    for (int angle : new int[]{0, 90, 180, 270}) {
      layout(angle, false);
      boolean small = angle >= 180, vertical = angle % 180 == 0;
      PaperView first = small ? app.controls.paper : app.top.paper;
      PaperView last = small ? app.top.paper : app.controls.paper;
      ReaderApp.Location end = last.currentPage().next;
      check("Consecutive pages start on the left or top at " + angle,
          first.currentPage().start.equals(start) && first.currentPage().next.equals(last.currentPage().start)
              && app.spreadEnd().equals(end));
      ui(() -> {
        app.turns.beginDrag(1);
        app.turns.drag(.6f, .5f, 0);
      });
      check("The trailing sheet lifts first at " + angle,
          first.turn == 0 && last.turn > .25f && app.position.equals(start));
      ui(() -> app.turns.cancel());
      swipe(app.controls.paper, vertical, true);
      until(() -> !app.turns.active, "cancel turn");
      check("Cancelled curl preserves both pages at " + angle,
          app.position.equals(start) && app.spreadEnd().equals(end));
      swipe(app.controls.paper, vertical, false);
      until(() -> !app.turns.active, "turn forward");
      check("A swipe across the binding lands on the next spread at " + angle,
          app.position.equals(end) && first.currentPage().start.equals(end));
      ui(() -> {
        app.turns.beginDrag(-1);
        app.turns.drag(.6f);
      });
      check("The leading sheet lifts on reverse at " + angle, last.turn == 0 && first.turn > .25f);
      ui(() -> app.turns.release(true));
      until(() -> !app.turns.active && app.position.equals(start), "reverse spread");
      layout(angle, true);
      String page = last.currentPage().text.toString();
      ReaderApp.Location next = last.currentPage().start;
      swipe(app.controls.paper, vertical, false);
      until(() -> !app.turns.active, "slide one page");
      check("The same passage crosses the hinge at " + angle,
          first.currentPage().text.toString().equals(page) && app.position.equals(next));
      ui(() -> app.turn(-1));
      until(() -> !app.turns.active && app.position.equals(start), "reverse slide");
    }
    ui(() -> {
      app.turn(1);
      app.turn(1);
      app.applyLayout(ReadingScreens.SMALL, ReadingScreens.Other.BLACK, false, false, 90);
    });
    until(() -> app.controls.paper.isLaidOut(), "solo layout");
    check("Layout change cancels the page and queued turn", app.position.equals(start)
        && !app.turns.active && app.turns.queued == 0);
    ui(() -> {
      app.turns.beginDrag(1);
      app.turns.drag(.6f, .5f, 0);
    });
    check("On one screen the held edge travels the full finger distance",
        Math.abs(app.controls.paper.turn - .3f) < .001f);
    ui(() -> {
      app.turns.cancel();
      app.controls.preferences();
      app.controls.findButton(app.controls.dialogSurface, "Page animations  ·  On").performClick();
      app.controls.dialog.dismiss();
    });
    ReaderApp.Location next = app.spreadEnd();
    swipe(app.controls.paper, false, false);
    check("Disabling motion also works for touch",
        !app.prefs.getBoolean("animate", true) && !app.turns.active && app.position.equals(next));
  }

  private void comics() throws Exception {
    File file = TestComics.rar4(app);
    app.prefs.edit().putInt(app.key(Uri.fromFile(file).toString()) + "comicPage", 0).apply();
    layout(90, true);
    open(file, "comic");
    for (int angle : new int[]{0, 90, 180, 270}) {
      layout(angle, true);
      boolean small = angle >= 180;
      until(() -> app.comics.page(true) != null && app.comics.page(false) != null, "comic pages");
      Bitmap second = app.comics.page(!small);
      check("Comic scan order at " + angle, app.comics.label(small).equals("1 / 4")
          && app.comics.label(!small).equals("2 / 4"));
      swipe(app.controls.root.getChildAt(0), angle % 180 == 0, false);
      check("Comic moves immediately to the new anchor at " + angle,
          app.comics.index() == 1 && app.comics.page(small).getPixel(0, 0) == second.getPixel(0, 0));
      until(() -> !app.comics.transition.active() && app.comics.page(!small) != null, "animated scans");
      ui(() -> app.comics.turn(-1));
      until(() -> !app.comics.transition.active() && app.comics.page(small) != null, "reverse scans");
    }
    ui(() -> {
      app.comics.turn(1);
      app.comics.turn(1);
      app.comics.turn(1);
    });
    until(() -> !app.comics.transition.active() && app.comics.page(true) != null, "odd final spread");
    check("The final lone scan sits on the left and shows 100%",
        app.comics.label(true).equals("4 / 4") && app.comics.page(false) == null && app.progressPercent() == 100);
    ui(() -> { app.comics.turn(-1); app.library(); });
    check("Leaving the comic releases transition scans", !app.comics.transition.active());
  }

  void exercise() throws Exception {
    boolean animate = app.animate, stacked = app.stackedReading, match = app.matchScreens;
    ReadingScreens screens = app.screens;
    ReadingScreens.Other other = app.otherScreen;
    int angle = app.rotation;
    try {
      verticalPixels();
      ui(() -> app.animate = true);
      layout(90, false);
      books();
      ui(() -> app.animate = true);
      comics();
    } finally {
      ui(() -> {
        if (app.controls.dialog != null) app.controls.dialog.dismiss();
        app.library();
        app.animate = animate;
        app.applyLayout(screens, other, match, stacked, angle);
      });
    }
  }
}
