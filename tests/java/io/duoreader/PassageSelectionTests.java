package io.duoreader;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.text.Layout;
import android.view.*;
import android.widget.*;
import java.io.*;
import org.json.*;

/** Real display gestures verify both source-page identities and rotated toolbar hit targets. */
public final class PassageSelectionTests extends FeatureTest {
  private final ReaderApp.Location opening = new ReaderApp.Location(0, 8);

  private View find(View view, String label) {
    if (label.contentEquals(
            view.getContentDescription() == null ? "" : view.getContentDescription())
        || view instanceof TextView && label.contentEquals(((TextView) view).getText()))
      return view;
    if (view instanceof ViewGroup)
      for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
        View found = find(((ViewGroup) view).getChildAt(i), label);
        if (found != null) return found;
      }
    return null;
  }

  private NumberedText field(View view) {
    if (view instanceof NumberedText) return (NumberedText) view;
    if (view instanceof ViewGroup)
      for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
        NumberedText found = field(((ViewGroup) view).getChildAt(i));
        if (found != null) return found;
      }
    return null;
  }

  private void shell(int display, String command) throws Exception {
    try (ParcelFileDescriptor fd =
            getUiAutomation().executeShellCommand("input -d " + display + " " + command);
        InputStream input = new FileInputStream(fd.getFileDescriptor())) {
      byte[] buffer = new byte[256];
      while (input.read(buffer) != -1) {}
    }
    waitForIdleSync();
  }

  private int display(PaperView paper) {
    return paper.getDisplay().getDisplayId();
  }

  private void tap(View host, String label, int display) throws Exception {
    until(
        () -> {
          View button = find(host, label);
          return button != null
              && button.isShown()
              && button.getWidth() > 0
              && !button.isLayoutRequested();
        },
        label + " target");
    int[] point = new int[2];
    ui(
        () -> {
          View button = find(host, label);
          int[] screen =
              ScreenCoordinates.point(button, button.getWidth() / 2f, button.getHeight() / 2f);
          point[0] = screen[0];
          point[1] = screen[1];
        });
    shell(display, "tap " + point[0] + " " + point[1]);
  }

  private void hold(PaperView paper, int offset) throws Exception {
    until(
        () ->
            paper.boundPage == paper.currentPage()
                && paper.getLayout() != null
                && !paper.isLayoutRequested(),
        "page layout");
    int[] point = new int[2];
    ui(
        () -> {
          Layout layout = paper.getLayout();
          int line = layout.getLineForOffset(offset);
          int[] screen =
              ScreenCoordinates.point(
                  paper,
                  paper.getPaddingLeft() + layout.getPrimaryHorizontal(offset),
                  paper.getPaddingTop()
                      + (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f);
          point[0] = screen[0];
          point[1] = screen[1];
        });
    shell(
        display(paper),
        "swipe " + point[0] + " " + point[1] + " " + point[0] + " " + point[1] + " 700");
    until(
        () ->
            paper.selectionActive
                && paper.selectionMode != null
                && paper.selectionMode.getCustomView().getWidth() > 0,
        "passage selection");
  }

  private void extend(PaperView paper) throws Exception {
    int before = paper.getSelectionEnd();
    int[] points = new int[4];
    ui(
        () -> {
          Layout layout = paper.getLayout();
          int target = Math.min(paper.getText().length(), before + 12);
          int fromLine = layout.getLineForOffset(before), toLine = layout.getLineForOffset(target);
          float gripY =
              layout.getLineBottom(fromLine)
                  + paper.dp(7)
                  - (layout.getLineTop(fromLine) + layout.getLineBottom(fromLine)) / 2f;
          int[] start =
              ScreenCoordinates.point(
                  paper,
                  paper.getPaddingLeft() + layout.getPrimaryHorizontal(before) + paper.dp(7),
                  paper.getPaddingTop() + layout.getLineBottom(fromLine) + paper.dp(7));
          int[] end =
              ScreenCoordinates.point(
                  paper,
                  paper.getPaddingLeft() + layout.getPrimaryHorizontal(target) + paper.dp(7),
                  paper.getPaddingTop()
                      + (layout.getLineTop(toLine) + layout.getLineBottom(toLine)) / 2f
                      + gripY);
          points[0] = start[0];
          points[1] = start[1];
          points[2] = end[0];
          points[3] = end[1];
        });
    shell(
        display(paper),
        "swipe " + points[0] + " " + points[1] + " " + points[2] + " " + points[3] + " 400");
    check(
        "Larger-screen selection handle extends the range at " + app.rotation,
        paper.getSelectionEnd() > before);
  }

  private void highlight(PaperView paper, String label) throws Exception {
    ReaderApp.Page source = paper.boundPage;
    int start = paper.getSelectionStart(),
        end = paper.getSelectionEnd(),
        count = app.marks.length();
    String quote = paper.getText().subSequence(start, end).toString();
    View toolbar = paper.selectionMode.getCustomView();
    FrameLayout host = (FrameLayout) paper.getParent();
    check(label + " toolbar stays on its own display", toolbar.getParent() == host);
    check(
        label + " toolbar stays inside the rotated host",
        toolbar.getLeft() >= 0
            && toolbar.getTop() >= 0
            && toolbar.getRight() <= host.getWidth()
            && toolbar.getBottom() <= host.getHeight());
    tap(toolbar, "Yellow highlight", display(paper));
    until(() -> app.marks.length() == count + 1, "saved highlight");
    JSONObject mark = app.marks.getJSONObject(count);
    check(
        label + " saves the selected page's exact passage",
        mark.getInt("chapter") == source.start.chapter
            && mark.getInt("start") == source.start.offset + start
            && mark.getInt("end") == source.start.offset + end
            && mark.getString("quote").equals(quote));
    check(label + " closes selection after saving", !paper.selectionActive);
  }

  private void picture(View view, String name) throws IOException {
    Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.RGB_565);
    try (OutputStream output = new FileOutputStream(new File(app.getFilesDir(), name + ".png"))) {
      view.draw(new Canvas(bitmap));
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, output);
    } finally {
      bitmap.recycle();
    }
  }

  void exercise() throws Exception {
    File fixture = TestBooks.create(app);
    ClipboardManager clipboard = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
    ClipData previousClip = clipboard.getPrimaryClip();
    int rotation = app.rotation, upperSize = app.upperFontSize, lowerSize = app.lowerFontSize;
    boolean match = app.matchScreens, separate = app.allowDifferentFontSizes;
    try {
      ui(
          () ->
              app.open(
                  new Library.Entry(Uri.fromFile(fixture).toString(), fixture.getName(), false)));
      until(
          () -> !app.busy && app.mode.equals("reading") && app.controls.paper != null,
          "fixture opened");
      ui(
          () -> {
            app.marks = new JSONArray();
            app.jump(opening);
          });
      for (int angle : new int[] {0, 90, 180, 270}) {
        ui(
            () -> {
              app.rotation = angle;
              app.matchScreens = false;
              app.allowDifferentFontSizes = true;
              app.upperFontSize = 22;
              app.lowerFontSize = 18;
              app.appearance();
              app.controls.hideControls();
            });
        until(
            () ->
                app.topPage != null
                    && app.bottomPage != null
                    && app.top.paper.boundPage == app.topPage,
            "rotated pages");
        PaperView upper = app.top.paper;
        hold(upper, 30);
        check(
            "Larger screen selects without navigating at " + angle,
            upper.getSelectionEnd() > upper.getSelectionStart()
                && app.position.equals(opening)
                && !app.controls.controlsVisible
                && app.controls.dialog == null);
        extend(upper);
        if (angle == 90)
          ui(
              () -> {
                try {
                  picture(app.top.pageHost, "larger-page-selection");
                } catch (IOException error) {
                  throw new RuntimeException(error);
                }
              });
        highlight(upper, "Larger page at " + angle);
        hold(upper, 30);
        PaperView lower = app.controls.paper;
        hold(lower, 30);
        check(
            "Selecting the smaller page clears the larger selection at " + angle,
            !upper.selectionActive && lower.selectionActive);
        highlight(lower, "Smaller page at " + angle);
      }
      ui(
          () -> {
            app.rotation = 90;
            app.matchScreens = true;
            app.appearance();
          });
      until(() -> !app.top.paper.isLayoutRequested(), "matched viewport");
      PaperView upper = app.top.paper;
      hold(upper, 30);
      highlight(upper, "Matched larger page");
      hold(upper, 30);
      shell(display(upper), "keyevent " + KeyEvent.KEYCODE_BACK);
      check(
          "Back cancels larger-page selection without leaving the book",
          !upper.selectionActive && app.mode.equals("reading") && app.position.equals(opening));
      hold(upper, 30);
      ui(() -> app.controls.readerMenu());
      check(
          "Smaller-screen dialogs clear larger-page selection",
          !upper.selectionActive && app.controls.dialog != null);
      ui(() -> app.controls.dialog.dismiss());
      hold(upper, 30);
      ReaderApp.Page source = upper.boundPage;
      int start = upper.getSelectionStart(), end = upper.getSelectionEnd();
      tap(upper.selectionMode.getCustomView(), "Note", display(upper));
      until(
          () -> app.controls.dialogSurface != null && field(app.controls.dialogSurface) != null,
          "note editor on smaller display");
      ui(() -> field(app.controls.dialogSurface).setText("Larger-page note\nSecond line"));
      tap(app.controls.dialogSurface, "Save note", app.bottom.getDisplay().getDisplayId());
      int note = app.marks.length() - 1;
      JSONObject mark = app.marks.getJSONObject(note);
      check(
          "Larger-page note retains its source and newlines",
          mark.getInt("chapter") == source.start.chapter
              && mark.getInt("start") == source.start.offset + start
              && mark.getInt("end") == source.start.offset + end
              && mark.getString("note").equals("Larger-page note\nSecond line"));
      until(() -> upper.noteHits.stream().anyMatch(hit -> hit.index == note), "larger note badge");
      int[] badge = new int[2];
      ui(
          () -> {
            PaperView.NoteHit hit =
                upper.noteHits.stream().filter(h -> h.index == note).findFirst().get();
            int[] point = ScreenCoordinates.point(upper, hit.rect.centerX(), hit.rect.centerY());
            badge[0] = point[0];
            badge[1] = point[1];
          });
      shell(display(upper), "tap " + badge[0] + " " + badge[1]);
      until(() -> app.controls.dialogSurface != null, "note badge opens detail");
      check(
          "Larger-page note badge opens its note on the smaller display",
          field(app.controls.dialogSurface) != null
              && field(app.controls.dialogSurface)
                  .getText()
                  .toString()
                  .contains("Larger-page note"));
      ui(() -> app.controls.dialog.dismiss());
      hold(upper, 30);
      String quote =
          upper
              .getText()
              .subSequence(upper.getSelectionStart(), upper.getSelectionEnd())
              .toString();
      tap(upper.selectionMode.getCustomView(), "Copy", display(upper));
      check(
          "Larger-page Copy copies the selected page's text",
          clipboard.getPrimaryClip() != null
              && clipboard
                  .getPrimaryClip()
                  .getItemAt(0)
                  .coerceToText(app)
                  .toString()
                  .equals(quote));
      android.os.SystemClock.sleep(6500);
      hold(upper, 30);
      tap(upper.selectionMode.getCustomView(), "Define", display(upper));
      until(
          () ->
              app.controls.dialogSurface != null
                  && find(app.controls.dialogSurface, "Look up another word") != null,
          "dictionary result opens");
      check(
          "Larger-page Define opens the smaller-screen dictionary and clears selection",
          !upper.selectionActive && find(app.controls.dialogSurface, "English dictionary") != null);
      // The result replaces the lookup window. Its views are laid out before Android finishes
      // animating that window into its final screen coordinates.
      getUiAutomation().waitForIdle(300, 4000);
      tap(app.controls.dialogSurface, "Back", app.bottom.getDisplay().getDisplayId());
      until(() -> app.controls.dialog == null, "dictionary dismissed");
      hold(upper, 30);
      ui(() -> app.controls.showControls());
      check(
          "Showing navigation clears larger-page selection",
          !upper.selectionActive && app.controls.controlsVisible);
      ui(() -> app.controls.hideControls());
      ReaderApp.Location before = app.position;
      shell(display(upper), ScreenCoordinates.gesture(upper, "swipe 400 300 100 300 250"));
      check(
          "Larger-screen swipes do not turn pages or open controls",
          !app.turns.active && app.position.equals(before) && !app.controls.controlsVisible);
      hold(upper, 30);
      ui(() -> app.turn(1));
      until(() -> !app.turns.active, "spread turned");
      check(
          "Page turning clears both selections",
          !upper.selectionActive && !app.controls.paper.selectionActive);
      hold(upper, 30);
      ui(() -> app.library());
      check("Returning to the library clears the larger selection", !upper.selectionActive);
    } finally {
      ui(
          () -> {
            app.endSelections();
            if (app.controls.dialog != null) app.controls.dialog.dismiss();
            app.rotation = rotation;
            app.matchScreens = match;
            app.allowDifferentFontSizes = separate;
            app.upperFontSize = upperSize;
            app.lowerFontSize = lowerSize;
            app.appearance();
            if (previousClip == null) clipboard.clearPrimaryClip();
            else clipboard.setPrimaryClip(previousClip);
          });
    }
  }
}
