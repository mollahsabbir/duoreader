package io.duoreader;

import android.net.Uri;
import android.view.*;
import java.io.File;

public final class ButtonTests extends FeatureTest {
  private void choose(String label) {
    ui(() -> app.controls.findButton(app.controls.dialogSurface, label).performClick());
  }

  private void button(int key, int repeats) {
    ui(() -> app.controls.routeControllerKey(new ReaderInput.ScreenKey(KeyEvent.ACTION_DOWN, key, repeats)));
  }

  private void open(File file, String mode) throws Exception {
    ui(() -> app.open(new Library.Entry(Uri.fromFile(file).toString(), file.getName(), false)));
    until(() -> app.mode.equals(mode) && !app.busy, "open " + mode);
  }

  void exercise() throws Exception {
    int a = KeyEvent.KEYCODE_BUTTON_A, right = KeyEvent.KEYCODE_DPAD_RIGHT;
    String legacy = "binding." + right, normal = "binding." + a, comic = "comicBinding." + a;
    String oldLegacy = app.prefs.getString(legacy, null), oldBook = app.prefs.getString(normal, null);
    java.util.Map<String, String> original = new java.util.HashMap<>();
    for (int key : ReadingBindings.KEYS)
      original.put("comicBinding." + key, app.prefs.getString("comicBinding." + key, null));
    int rotation = app.rotation;
    try {
      ui(() -> {
        app.library();
        app.prefs.edit().putString(legacy, "library").remove(normal).remove(comic).apply();
      });
      until(() -> !app.loadingFolder, "library");
      check("The D-pad stays fixed even with a legacy binding",
          !app.bindings.contains(right) && !app.bindings.set(right, ReadingBindings.Action.MENU));
      ui(() -> app.controls.preferences());
      choose("Reading buttons");
      check("Both profiles are available before opening a book",
          app.controls.findButton(app.controls.dialogSurface, "Books") != null
              && app.controls.findButton(app.controls.dialogSurface, "Comics") != null);
      for (int angle : new int[]{0, 90, 180, 270}) {
        ui(() -> {
          app.rotation = angle;
          app.appearance();
        });
        until(() -> app.controls.dialogSurface.getRotation() == angle, "rotate menu");
        View books = app.controls.findButton(app.controls.dialogSurface, "Books");
        View comics = app.controls.findButton(app.controls.dialogSurface, "Comics");
        int raw = new int[]{right, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_UP}[angle / 90];
        ui(() -> {
          books.requestFocusFromTouch();
          app.controls.dialog.dispatchKeyEvent(new KeyEvent(0, 0, KeyEvent.ACTION_DOWN, raw,
              0, 0, -1, 0, 0, InputDevice.SOURCE_GAMEPAD));
        });
        check("Physical D-pad moves to the button on the right at " + angle, comics.hasFocus());
      }
      choose("Comics");
      choose("A  ·  Turn forward");
      check("Comic choices exclude text size",
          app.controls.findButton(app.controls.dialogSurface, "Font size +") == null);
      choose("Turn backward");
      check("Comic changes persist independently",
          new ReadingBindings(app.prefs, true).get(a) == ReadingBindings.Action.PREVIOUS
              && app.bindings.get(a) == ReadingBindings.Action.NEXT);
      ui(() -> {
        app.controls.dialog.dismiss();
        app.rotation = 90;
        app.appearance();
      });
      open(TestBooks.create(app), "reading");
      ui(() -> app.jump(new ReaderApp.Location(0, 0)));
      ReaderApp.Location start = app.position, next = app.turnTarget(1);
      button(a, 1);
      check("Holding A from the shelf does not skip the opening page",
          !app.turns.active && app.position.equals(start));
      button(a, 0);
      until(() -> !app.turns.active, "A in book");
      check("A turns exactly once in books", app.position.equals(next));
      button(KeyEvent.KEYCODE_DPAD_LEFT, 0);
      until(() -> !app.turns.active, "go back");
      button(right, 0);
      until(() -> !app.turns.active, "go forward");
      check("Legacy direction overrides are ignored", app.position.equals(next) && app.readingDocument());
      open(TestComics.rar4(app), "comic");
      ui(() -> {
        for (int i = 0; i < 4 && app.comics.index() > 0; i++) app.comics.turn(-1);
      });
      button(right, 0);
      button(a, 0);
      check("Comic A runs the customized action", app.comics.index() == 0);
      button(KeyEvent.KEYCODE_BUTTON_START, 0);
      choose("Reading buttons");
      choose("Reset comic buttons");
      ui(() -> app.controls.dialog.dismiss());
      button(a, 0);
      check("Reset makes A turn forward in comics", app.comics.index() == app.screens.step(app.stackedReading));
      button(KeyEvent.KEYCODE_DPAD_CENTER, 0);
      check("Comic controls remain accessible", app.comics.focused());
      button(KeyEvent.KEYCODE_BUTTON_B, 0);
      check("Back exits controls without leaving the comic", !app.comics.focused() && app.mode.equals("comic"));
    } finally {
      ui(() -> {
        if (app.controls.dialog != null) app.controls.dialog.dismiss();
        android.content.SharedPreferences.Editor restore =
            app.prefs.edit().putString(legacy, oldLegacy).putString(normal, oldBook);
        original.forEach(restore::putString);
        restore.apply();
        app.library();
        app.rotation = rotation;
        app.appearance();
      });
    }
  }
}
