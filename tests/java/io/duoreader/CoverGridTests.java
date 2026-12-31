package io.duoreader;

import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class CoverGridTests extends FeatureTest {
  private void press(int key) {
    ui(() -> app.controls.routeControllerKey(new KeyEvent(KeyEvent.ACTION_DOWN, key)));
  }

  private void tap(int index) {
    ui(() -> {
      AbsListView list = app.controls.list;
      list.performItemClick(list.getChildAt(index - list.getFirstVisiblePosition()), index,
          list.getItemIdAtPosition(index));
    });
  }

  private Button action(String label) {
    ArrayList<View> matches = new ArrayList<>();
    ui(() -> app.controls.root.findViewsWithText(matches, label, View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION));
    for (View view : matches)
      if (view instanceof Button && view.isShown()) return (Button) view;
    throw new AssertionError("Missing toolbar button " + label);
  }

  private boolean fullyVisible(int position) {
    AbsListView list = app.controls.list;
    View tile = list.getChildAt(position - list.getFirstVisiblePosition());
    return tile != null && tile.getTop() >= list.getPaddingTop()
        && tile.getBottom() <= list.getHeight() - list.getPaddingBottom();
  }

  private void makeCollection(File comics) throws IOException {
    comics.mkdirs();
    for (int i = 0; i < 10; i++) {
      File file = new File(comics, "Volume " + (i + 1) + ".cbz");
      try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(file))) {
        out.putNextEntry(new ZipEntry("cover.png"));
        int color = Color.HSVToColor(new float[] {i * 33, .75f, .8f});
        int height = i == 0 ? 1728 : i == 1 ? 320 : i == 2 ? 640 : 480 + i % 3 * 20;
        out.write(TestComics.image(color, i == 0 ? 1080 : 320, height));
        out.closeEntry();
      }
    }
  }

  private Rect jacket(int position) throws Exception {
    View tile = app.controls.list.getChildAt(position);
    int w = tile.getWidth(), h = tile.getHeight();
    Bitmap art = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    try {
      ui(() -> tile.draw(new Canvas(art)));
      int x = 0, y = 0;
      while (x < w / 2 && art.getPixel(x, h / 2) == Color.BLACK) x++;
      while (y < h / 2 && art.getPixel(w / 2, y) == Color.BLACK) y++;
      int color = app.entries.get(position).cover.getPixel(0, 0);
      check("Artwork fills the jacket vertically at position " + position,
          y < h / 4 && art.getPixel(w / 2, y + 2) == color && art.getPixel(w / 2, h - y - 3) == color);
      return new Rect(x, y, w - x, h - y);
    } finally {
      art.recycle();
    }
  }

  private void largeShelf() throws Exception {
    for (int angle : new int[]{0, 90}) {
      ui(() -> app.applyLayout(ReadingScreens.LARGE, ReadingScreens.Other.BLACK,
          app.matchScreens, app.stackedReading, angle));
      int columns = angle == 90 ? 3 : 5;
      int last = angle == 90 ? 8 : 9;
      until(() -> app.controls.activity == app.top && app.top.pageHost.getRotation() == angle
          && app.controls.list instanceof GridView && app.controls.list.getChildCount() >= 9,
          "switch shelf to large screen");
      check("Large screen shows complete rows at " + angle,
          ((GridView) app.controls.list).getNumColumns() == columns
              && fullyVisible(0) && fullyVisible(last) && app.controls.list.getLastVisiblePosition() == last);
      capture(app.controls.root, "cover-grid-large-" + angle);
    }
    ui(() -> app.applyLayout(ReadingScreens.BOTH, ReadingScreens.Other.BLACK,
        app.matchScreens, app.stackedReading, 90));
    until(() -> app.controls.activity == app.bottom && fullyVisible(0) && fullyVisible(8),
        "shelf restored on smaller screen");
  }

  void exercise() throws Exception {
    String root = app.root, folder = app.folder;
    ArrayDeque<String> parents = new ArrayDeque<>(app.folders);
    boolean grid = app.coverGrid;
    ShelfScale originalScale = app.shelfScale;
    ReadingScreens screens = app.screens;
    ReadingScreens.Other other = app.otherScreen;
    int rotation = app.rotation;
    LibrarySort order = app.librarySort;
    File shelf = new File(app.getCacheDir(), "Shelf");
    makeCollection(new File(shelf, "Comics"));
    for (String name : new String[]{"Egrets", "Forecast", "Gulls", "Hidden coast", "Iris", "Jetty"})
      Files.write(new File(shelf, name + ".txt").toPath(), new byte[]{65});
    TestCovers.prepare(this, new File(shelf, "Beacon.epub"));
    Files.copy(TestComics.zip(app).toPath(), new File(shelf, "Clouds.cbz").toPath(),
        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    try {
      ui(() -> {
        app.applyLayout(ReadingScreens.BOTH, ReadingScreens.Other.BLACK,
            app.matchScreens, app.stackedReading, 90);
        app.setLibrarySort(LibrarySort.NAME);
        app.setShelfScale(ShelfScale.HEIGHT);
        app.setRoot(Uri.fromFile(shelf).toString());
        app.setCoverGrid(true);
      });
      until(() -> !app.loadingFolder && app.entries.size() == 9 && app.controls.list instanceof GridView,
          "cover gallery");
      ui(() -> app.controls.preview(app.entries.get(1)));
      until(() -> app.selected.heroCover != null && app.selected.cover != null
          && app.entries.get(2).cover != null, "book artwork");
      check("The path-based cover appears in both the gallery and large preview",
          app.selected.hasCover && app.selected.cover.getWidth() == 256
              && app.selected.heroCover.getWidth() == 320);
      check("Artwork replaces text previews in the saved gallery view",
          app.browserPrefs.getBoolean("coverGrid", false) && app.selectedPreview == null);
      check("Unknown sizing uses the original full-height default",
          ShelfScale.stored("unknown") == ShelfScale.HEIGHT);
      check("Fit and fill preserve proportions and stretch uses both edges",
          ShelfScale.FIT.bounds(200, 300, 1).equals(new RectF(0, 50, 200, 250))
              && ShelfScale.FILL.bounds(200, 300, .5f).equals(new RectF(0, -50, 200, 350))
              && ShelfScale.HEIGHT.bounds(200, 300, .5f).equals(new RectF(25, 0, 175, 300))
              && ShelfScale.STRETCH.bounds(200, 300, .5f).equals(new RectF(0, 0, 200, 300)));
      ui(() -> app.controls.preferences());
      for (ShelfScale scale : new ShelfScale[]{ShelfScale.STRETCH, ShelfScale.FILL,
          ShelfScale.FIT, ShelfScale.HEIGHT}) {
        View option = app.controls.findButton(app.controls.dialogSurface, scale.label);
        ui(option::performClick);
        check(scale.label + " is selected and saved", option.isSelected()
            && app.shelfScale == scale
            && scale.name().equals(app.browserPrefs.getString("shelfScale", "")));
      }
      capture(app.controls.dialogSurface, "cover-options");
      ui(() -> app.controls.dialog.dismiss());
      Button toggle = action("Switch to list");
      check("The toolbar offers a visible return to list view",
          toggle.getContentDescription().equals("Switch to list")
              && toggle.getCompoundDrawables()[0] != null);
      for (int angle : new int[]{0, 180, 270, 90}) {
        ui(() -> {
          app.rotation = angle;
          app.appearance();
        });
        until(() -> app.controls.root.getRotation() == angle && app.controls.list.getChildCount() >= 4,
            "gallery " + angle);
        GridView items = (GridView) app.controls.list;
        int columns = items.getNumColumns();
        boolean portrait = angle == 90 || angle == 270;
        int visible = Math.min(9, columns * (portrait ? 3 : 2));
        check("Whole rows fit under the toolbar at " + angle,
            (portrait ? columns == 3 : columns == 4 || columns == 5)
                && fullyVisible(0) && fullyVisible(visible - 1)
                && items.getLastVisiblePosition() == visible - 1);
        check("Readable tiles and a folder name at " + angle,
            columns >= 2 && items.getChildAt(0) instanceof CoverTile
                && items.getChildAt(0).getContentDescription().toString().contains("Comics")
                && items.getChildAt(0).getWidth() >= app.controls.dp(80));
        if (angle == 0) capture(app.controls.root, "cover-grid-landscape");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        check("Down moves by one grid row at " + angle, app.selectedIndex() == columns + 1);
        press(KeyEvent.KEYCODE_DPAD_UP);
        check("Up returns to the selected book at " + angle, app.selectedIndex() == 1);
      }
      press(KeyEvent.KEYCODE_DPAD_RIGHT);
      check("Right selects the comic without opening it", app.mode.equals("library")
          && app.selected.name.equals("Clouds.cbz"));
      press(KeyEvent.KEYCODE_DPAD_LEFT);
      check("Left returns to the previous tile", app.selectedIndex() == 1);
      capture(app.controls.root, "cover-grid");
      capture(app.top.paper, "cover-preview");
      tap(0);
      until(() -> !app.loadingFolder && app.entries.size() == 10 && fullyVisible(8),
          "ten books in collection");
      ui(() -> {
        app.controls.list.setSelection(0);
        app.controls.preview(app.entries.get(0));
      });
      until(() -> app.selected.heroCover != null
          && app.entries.subList(0, 9).stream().allMatch(entry -> entry.cover != null), "comic covers");
      check("Square and narrow covers have equal backdrops", jacket(2).equals(jacket(3)));
      Rect rect = jacket(2);
      check("Shelf jackets use a two-to-three ratio", Math.abs(rect.width() * 3 - rect.height() * 2) <= 5);
      check("Compact header identifies the folder and counts books",
          "Comics".contentEquals(app.controls.pathLabel.getText())
              && "10 books".contentEquals(app.controls.libraryStatus.getText()));
      check("Nine covers fit with a tenth below the fold",
          fullyVisible(0) && fullyVisible(8) && app.controls.list.getLastVisiblePosition() == 8);
      check("The large preview preserves the original comic cover resolution",
          app.selected.heroCover.getWidth() == 1080 && app.selected.heroCover.getHeight() == 1728);
      capture(app.controls.root, "cover-grid-ten");
      largeShelf();
      check("Selection survives switching panels", app.selectedIndex() == 0);
      press(KeyEvent.KEYCODE_DPAD_DOWN);
      press(KeyEvent.KEYCODE_DPAD_DOWN);
      check("Down twice reaches the start of row three", app.selectedIndex() == 6);
      check("The first three rows stay in place until the selection leaves them",
          fullyVisible(0) && fullyVisible(8));
      press(KeyEvent.KEYCODE_DPAD_DOWN);
      until(() -> fullyVisible(9), "last row in view");
      check("D-pad reaches and stops at the final partial row", app.selectedIndex() == 9);
      press(KeyEvent.KEYCODE_DPAD_RIGHT);
      check("No phantom book after the tenth cover", app.selectedIndex() == 9);
      press(KeyEvent.KEYCODE_DPAD_UP);
      check("Backing up one row keeps the tenth book in view",
          app.selectedIndex() == 6 && fullyVisible(9) && fullyVisible(3));
      ui(action("Parent folder")::performClick);
      until(() -> !app.loadingFolder && app.entries.size() == 9 && fullyVisible(2), "back to shelf");
      tap(2);
      check("Touch selects a different cover for preview", app.selectedIndex() == 2
          && app.mode.equals("library"));
      tap(2);
      until(() -> app.mode.equals("comic"), "selected cover opens");
      ui(app::library);
      until(() -> !app.loadingFolder && app.selectedIndex() == 2, "selection restored");
      ui(action("Switch to list")::performClick);
      until(() -> app.controls.list instanceof ListView && !app.previewLoading, "rows restored");
      check("Both layouts share the same selection and sort", app.selectedIndex() == 2
          && app.librarySort == LibrarySort.NAME && !app.browserPrefs.getBoolean("coverGrid", true));
    } finally {
      ui(() -> {
        app.library();
        app.applyLayout(screens, other, app.matchScreens, app.stackedReading, rotation);
        app.setCoverGrid(grid);
        app.setShelfScale(originalScale);
        app.setLibrarySort(order);
        app.setRoot(root);
        app.folders.clear();
        app.folders.addAll(parents);
        app.loadFolder(folder);
      });
    }
  }
}
