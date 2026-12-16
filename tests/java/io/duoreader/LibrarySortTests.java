package io.duoreader;

import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import java.io.File;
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

  void exercise() throws Exception {
    String oldRoot = app.root, oldFolder = app.folder;
    ArrayDeque<String> oldParents = new ArrayDeque<>(app.folders);
    LibrarySort oldSort = app.librarySort;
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
    } finally {
      ui(() -> {
        app.library();
        app.setLibrarySort(oldSort);
        app.setRoot(oldRoot);
        app.folders.clear();
        app.folders.addAll(oldParents);
        app.loadFolder(oldFolder);
      });
    }
  }
}
