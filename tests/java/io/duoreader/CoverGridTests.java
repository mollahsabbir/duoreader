package io.duoreader;

import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.util.ArrayDeque;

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

  void exercise() throws Exception {
    String root = app.root, folder = app.folder;
    ArrayDeque<String> parents = new ArrayDeque<>(app.folders);
    boolean grid = app.coverGrid;
    int rotation = app.rotation;
    LibrarySort order = app.librarySort;
    File shelf = new File(app.getCacheDir(), "Shelf");
    new File(shelf, "Comics").mkdirs();
    for (String name : new String[]{"Egrets", "Forecast", "Gulls", "Hidden coast", "Iris", "Jetty"})
      Files.write(new File(shelf, name + ".txt").toPath(), new byte[]{65});
    TestCovers.prepare(this, new File(shelf, "Beacon.epub"));
    Files.copy(TestComics.zip(app).toPath(), new File(shelf, "Clouds.cbz").toPath(),
        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    try {
      ui(() -> {
        app.setLibrarySort(LibrarySort.NAME);
        app.setRoot(Uri.fromFile(shelf).toString());
        app.setCoverGrid(true);
      });
      until(() -> !app.loadingFolder && app.entries.size() == 9 && app.controls.list instanceof GridView,
          "cover gallery");
      ui(() -> app.controls.preview(app.entries.get(1)));
      until(() -> app.selected.heroCover != null && app.selected.cover != null
          && app.entries.get(2).cover != null, "book artwork");
      check("The path-based cover appears in both the gallery and large preview",
          app.selected.hasCover && app.selected.cover.getWidth() == 176
              && app.selected.heroCover.getWidth() == 320);
      check("Artwork replaces text previews in the saved gallery view",
          app.browserPrefs.getBoolean("coverGrid", false) && app.selectedPreview == null);
      Button toggle = (Button) app.controls.findButton(app.controls.root, "");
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
        check("Readable tiles and a folder name at " + angle,
            columns >= 2 && items.getChildAt(0) instanceof CoverTile
                && items.getChildAt(0).getContentDescription().toString().contains("Comics")
                && items.getChildAt(0).getWidth() >= app.controls.dp(80));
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
      tap(2);
      check("Touch selects a different cover for preview", app.selectedIndex() == 2
          && app.mode.equals("library"));
      tap(2);
      until(() -> app.mode.equals("comic"), "selected cover opens");
      ui(app::library);
      until(() -> !app.loadingFolder && app.selectedIndex() == 2, "selection restored");
      ui(() -> app.setCoverGrid(false));
      until(() -> app.controls.list instanceof ListView && !app.previewLoading, "rows restored");
      check("Both layouts share the same selection and sort", app.selectedIndex() == 2
          && app.librarySort == LibrarySort.NAME && !app.browserPrefs.getBoolean("coverGrid", true));
    } finally {
      ui(() -> {
        app.library();
        app.rotation = rotation;
        app.appearance();
        app.setCoverGrid(grid);
        app.setLibrarySort(order);
        app.setRoot(root);
        app.folders.clear();
        app.folders.addAll(parents);
        app.loadFolder(folder);
      });
    }
  }
}
