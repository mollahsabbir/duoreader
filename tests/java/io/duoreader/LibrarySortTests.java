package io.duoreader;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ListView;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class LibrarySortTests extends FeatureTest {
  Library.Entry item(String name) {
    for (Library.Entry entry : app.entries) if (entry.name.equals(name)) return entry;
    throw new AssertionError("Missing " + name);
  }

  List<String> names() {
    List<String> result = new ArrayList<>();
    for (Library.Entry entry : app.entries) result.add(entry.name);
    return result;
  }

  void choose(LibrarySort sort) throws Exception {
    ui(() -> {
      app.controls.findButton(app.controls.root, "Sort").performClick();
      View choice = app.controls.findButton(app.controls.dialogSurface, sort.label);
      if (choice == null) throw new AssertionError("Missing sort option " + sort.label);
      choice.performClick();
    });
    until(() -> !app.loadingFolder && app.controls.dialog == null, "sorted rows");
  }

  void read(String name, String mode) throws Exception {
    ui(() -> app.enter(item(name)));
    until(() -> mode.equals(app.mode) && !app.busy, name);
    ui(app::library);
    until(() -> !app.loadingFolder && app.controls.list != null, "returned to library");
  }

  private void capture(View view, String name) throws Exception {
    Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
    try (FileOutputStream out = app.openFileOutput(name + ".png", 0)) {
      ui(() -> view.draw(new Canvas(bitmap)));
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
    } finally {
      bitmap.recycle();
    }
  }

  private void measureBrowser() throws Exception {
    File shelf = new File(app.getCacheDir(), "Reading shelf");
    File guides = new File(shelf, "Field guides");
    guides.mkdirs();
    for (String group : new String[]{"Comics", "Night reading"}) new File(shelf, group).mkdirs();
    for (String title : new String[]{"Cloud atlas", "Coastal birds", "Forest trails", "Stone and soil"})
      Files.write(new File(guides, title + ".md").toPath(), title.getBytes(StandardCharsets.UTF_8));
    String[] books = {"Across the Estuary", "After the Rain", "Alpine Paths", "Between Islands",
        "Birds at Dawn", "Coastal Notes", "Copper Hills", "Evening Signals", "Far Shore", "Field Maps",
        "Glass Orchard", "Hidden Creeks", "Island Journal", "Lake Paths", "Marshland", "Night Letters",
        "Open Water", "Paper Towns", "River Stones", "Small Voyages", "Tide Lines", "Winter Tales"};
    for (int i = 0; i < books.length; i++)
      Files.write(new File(shelf, books[i] + (i % 2 == 0 ? ".md" : ".txt")).toPath(),
          books[i].getBytes(StandardCharsets.UTF_8));
    ui(() -> {
      app.setLibrarySort(LibrarySort.NAME);
      app.setRoot(Uri.fromFile(shelf).toString());
      app.setCollectionIcon(Uri.fromFile(new File(shelf, "Comics")).toString(), "lightning");
      app.setCollectionIcon(Uri.fromFile(guides).toString(), "tornado");
      app.setCollectionIcon(Uri.fromFile(new File(shelf, "Night reading")).toString(), "bat");
    });
    until(() -> !app.loadingFolder && app.entries.size() == books.length + 3, "populated shelf");
    for (int angle : new int[]{90, 0, 180, 270}) {
      ui(() -> {
        app.rotation = angle;
        app.appearance();
      });
      boolean portrait = ReadingOrientation.swapsAxes(angle);
      until(() -> (app.controls.root.getHeight() > app.controls.root.getWidth()) == portrait
          && app.controls.list.getChildCount() > 0, "rotated library");
      ui(() -> {
        ListView list = app.controls.list;
        list.setSelectionFromTop(1, list.getChildAt(0).getHeight() + list.getDividerHeight());
        app.controls.preview(item("Field guides"));
      });
      until(() -> !app.previewLoading && app.selectedPreview != null
          && app.selected.name.equals("Field guides"), "collection details");
      if (angle == 90) {
        capture(app.controls.root, "library-small");
        capture(app.top.paper, "library-large");
      }
      final int[] rows = new int[1], smallest = {Integer.MAX_VALUE};
      ui(() -> {
        ListView list = app.controls.list;
        for (int i = 0; i < list.getChildCount(); i++) {
          View row = list.getChildAt(i);
          if (row.getTop() >= list.getPaddingTop()
              && row.getBottom() <= list.getHeight() - list.getPaddingBottom()) rows[0]++;
          smallest[0] = Math.min(smallest[0], row.getHeight());
        }
      });
      check(angle + "° shows " + rows[0] + " complete entries with touch targets of at least 48 dp",
          rows[0] >= (portrait ? 8 : 5) && smallest[0] >= app.controls.dp(48));
      check("Sorting, creation and the library menu remain accessible at " + angle + "°",
          app.controls.findButton(app.controls.root, "Sort").isShown()
              && app.controls.findButton(app.controls.root, "+").isShown()
              && app.controls.findButton(app.controls.root, "Menu").isShown());
    }
    ui(() -> app.controls.routeControllerKey(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_R1)));
    check("R1 opens the same sort picker as the toolbar",
        app.controls.dialog != null && app.controls.findButton(app.controls.dialogSurface, LibrarySort.OPENED.label) != null);
    ui(() -> app.controls.dialog.dismiss());
    android.widget.Button sort =
        (android.widget.Button) app.controls.findButton(app.controls.root, "Sort");
    check("Sort and Resume have toolbar icons", sort.getCompoundDrawables()[0] != null
        && app.controls.resumeButton.getCompoundDrawables()[0] != null);
    ui(() -> app.controls.readerMenu());
    check("Library menu omits the reading guide",
        app.controls.findButton(app.controls.dialogSurface, "Button guide") == null);
    for (String label : new String[] {"Refresh library", "Sort books & collections",
        "Manage selected item", "Import files…", "Close app"}) {
      android.widget.Button item =
          (android.widget.Button) app.controls.findButton(app.controls.dialogSurface, label);
      check("Library menu icon for " + label, item != null && item.getCompoundDrawables()[0] != null);
    }
    ui(() -> app.controls.dialog.dismiss());
  }

  void exercise() throws Exception {
    String oldRoot = app.root, oldFolder = app.folder;
    ArrayDeque<String> oldParents = new ArrayDeque<>(app.folders);
    LibrarySort oldSort = app.librarySort;
    int oldRotation = app.rotation;
    File dir = new File(app.getCacheDir(), "library-sort-fixtures");
    File shelf = new File(dir, "Shelf");
    shelf.mkdirs();
    File text = new File(dir, "Amber.txt"), notes = new File(dir, "Dune.md"),
        book = new File(dir, "Cedar.epub"), comic = new File(dir, "Birch.cbz");
    Files.write(text.toPath(), "Generated text".getBytes(StandardCharsets.UTF_8));
    Files.write(notes.toPath(), "# Generated notes".getBytes(StandardCharsets.UTF_8));
    Files.copy(TestBooks.create(app).toPath(), book.toPath(), StandardCopyOption.REPLACE_EXISTING);
    Files.copy(TestComics.zip(app).toPath(), comic.toPath(), StandardCopyOption.REPLACE_EXISTING);
    long date = 1600000000000L;
    for (File f : new File[]{text, notes, book, comic}) {
      if (!f.setLastModified(f == notes ? date + 30000 : f == book ? date + 20000 : date))
        throw new AssertionError("Fixture timestamps unavailable");
    }
    try {
      ui(() -> {
        app.library();
        app.setLibrarySort(LibrarySort.NAME);
        app.setRoot(Uri.fromFile(dir).toString());
      });
      until(() -> !app.loadingFolder && app.entries.size() == 5, "fixture list");
      check("Default file names are alphabetical with collections first",
          names().equals(Arrays.asList("Shelf", "Amber.txt", "Birch.cbz", "Cedar.epub", "Dune.md")));
      ui(() -> app.controls.preview(item("Cedar.epub")));
      File incoming = new File(dir, "Incoming.txt");
      Files.write(incoming.toPath(), new byte[] {65});
      until(() -> !app.loadingFolder && app.entries.size() == 6, "automatic addition");
      check("An external addition retains the selected book",
          app.selected.name.equals("Cedar.epub"));
      Files.delete(incoming.toPath());
      until(() -> !app.loadingFolder && app.entries.size() == 5, "automatic removal");
      ui(() -> app.open(item("Cedar.epub")));
      until(() -> !app.busy && app.mode.equals("reading"), "read during change");
      Files.write(incoming.toPath(), new byte[] {66});
      ui(app::library);
      until(() -> !app.loadingFolder && app.entries.size() == 6, "return to changed folder");
      check("Returning to the library refreshes name sorting", item("Incoming.txt") != null);
      Files.delete(incoming.toPath());
      until(() -> !app.loadingFolder && app.entries.size() == 5, "remove while browsing");
      choose(LibrarySort.NAME_DESC);
      check("Reverse file name sorting preserves the selected document URI",
          names().equals(Arrays.asList("Shelf", "Dune.md", "Cedar.epub", "Birch.cbz", "Amber.txt"))
              && app.selected.uri.equals(Uri.fromFile(book).toString()));
      choose(LibrarySort.MODIFIED);
      check("Modification time uses the provider date and breaks ties by file name",
          names().equals(Arrays.asList("Shelf", "Dune.md", "Cedar.epub", "Amber.txt", "Birch.cbz")));
      choose(LibrarySort.TYPE);
      check("File type groups comics, EPUB, Markdown and text",
          names().equals(Arrays.asList("Shelf", "Birch.cbz", "Cedar.epub", "Dune.md", "Amber.txt")));
      for (Library.Entry entry : app.entries) app.prefs.edit().remove(app.key(entry.uri) + "lastOpened").commit();
      choose(LibrarySort.OPENED);
      read("Cedar.epub", "reading");
      read("Birch.cbz", "comic");
      read("Dune.md", "editing");
      check("Opening EPUB, comic and text documents immediately updates the reading order",
          names().equals(Arrays.asList("Shelf", "Dune.md", "Birch.cbz", "Cedar.epub", "Amber.txt")));
      long stamp = app.stateStore.lastOpened(Uri.fromFile(notes).toString());
      ui(app::save);
      check("Saving without opening a document leaves the reading order intact",
          stamp > 1 && stamp == app.stateStore.lastOpened(Uri.fromFile(notes).toString()));
      ui(() -> app.enter(item("Shelf")));
      until(() -> !app.loadingFolder && app.entries.isEmpty(), "nested collection");
      ui(app::parent);
      until(() -> !app.loadingFolder && app.entries.size() == 5, "parent collection");
      check("The sort choice persists across folders and resolves after a restart",
          app.selected.name.equals("Shelf") && names().get(1).equals("Dune.md")
              && LibrarySort.stored(app.browserPrefs.getString("sort", "")) == LibrarySort.OPENED
              && LibrarySort.stored("retired-choice") == LibrarySort.NAME);

      SharedPreferences history = getTargetContext().getSharedPreferences("sort-test-history", 0);
      history.edit().clear().putString("lastUri", "old-book").commit();
      BookStateStore store = new BookStateStore(history);
      store.migrateLastOpened();
      store.relocate("old-book", "new-book");
      check("An update and a subsequent file move keep the known most recent book",
          store.lastOpened("old-book") == 1 && store.lastOpened("new-book") == 1
              && store.lastOpened("unread") == 0);
      measureBrowser();
    } finally {
      ui(() -> {
        app.library();
        app.rotation = oldRotation;
        app.appearance();
        app.setLibrarySort(oldSort);
        app.setRoot(oldRoot);
        app.folders.clear();
        app.folders.addAll(oldParents);
        app.loadFolder(oldFolder);
      });
    }
  }
}
