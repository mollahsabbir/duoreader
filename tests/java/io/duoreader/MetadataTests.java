package io.duoreader;

import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.json.JSONObject;

/** Metadata must survive losing the original private preferences or moving the whole library. */
public final class MetadataTests extends FeatureTest {
  private void visit(String root) throws Exception {
    ui(() -> app.setRoot(root));
    until(() -> !app.loadingFolder && !app.busy, "metadata fixtures");
    app.metadata.awaitWrites();
  }

  private void local() throws Exception {
    File root = new File(app.getCacheDir(), "portable-" + System.nanoTime());
    File series = new File(root, "Series");
    series.mkdirs();
    File book = new File(series, "Story.epub"), record = new File(series, "Story.duoreader");
    Files.copy(TestBooks.create(app).toPath(), book.toPath());
    Files.write(new File(series, "Twin.md").toPath(), new byte[0]);
    Files.write(new File(series, "Twin.txt").toPath(), new byte[0]);
    String parent = Uri.fromFile(series).toString(), uri = Uri.fromFile(book).toString();
    String key = app.key(uri);
    app.prefs.edit().putInt(key + "chapter", 1).putInt(key + "offset", 20)
        .putLong(key + "lastOpened", 17).commit();
    app.collectionPrefs.edit().putString("icon." + Library.id(parent), "cat").commit();
    visit(Uri.fromFile(root).toString());
    MetadataFiles files = new MetadataFiles(app, parent);
    check("A new library exports existing progress in unopened collections",
        record.isFile() && files.read("Story.duoreader", "book").getInt("offset") == 20);
    check("Same-stem books use unambiguous sidecars",
        new File(series, "Twin.md.duoreader").isFile()
            && new File(series, "Twin.txt.duoreader").isFile() && files.entries.size() == 3);
    check("A custom collection icon is portable",
        files.read(MetadataFiles.FOLDER, "folder").getString("icon").equals("cat"));
    ui(() -> app.setCollectionIcon(parent, "rocket"));
    Library.Entry entry = files.entries.stream().filter(e -> e.uri.equals(uri)).findFirst().get();
    ui(() -> app.open(entry));
    until(() -> app.mode.equals("reading") && !app.busy, "portable EPUB");
    ui(() -> {
      app.jump(new ReaderApp.Location(5, 42));
      app.bookmark();
      app.addMark("note", app.position, app.position.offset + 3, "Generated note", "abc");
      app.library();
    });
    until(() -> !app.loadingFolder, "back to collection");
    app.metadata.awaitWrites();
    JSONObject saved = files.read("Story.duoreader", "book");
    check("Portable reading state includes bookmarks and notes, without absolute URIs",
        saved.getJSONArray("marks").length() == 2 && saved.getInt("chapter") == 5
            && !saved.toString().contains("file:"));
    File copy = new File(root, "Copied");
    copy.mkdirs();
    for (String name : new String[] {"folder.duoreader", "Story.epub", "Story.duoreader"})
      Files.copy(new File(series, name).toPath(), new File(copy, name).toPath());
    String copied = Uri.fromFile(copy).toString();
    visit(Uri.fromFile(root).toString());
    check("A copied folder restores its icon under a new URI",
        app.collectionIcon(copied).equals("rocket"));
    Library.Entry duplicate = Library.list(app, copied).get(0);
    ui(() -> app.open(duplicate));
    until(() -> app.mode.equals("reading") && !app.busy, "open copied book");
    check("A new URI restores the exact passage and both marks",
        app.position.chapter == 5 && app.position.offset == 42 && app.bookmarked()
            && app.marks.length() == 2);
    ui(app::library);
    until(() -> !app.loadingFolder, "return from copy");
    app.metadata.awaitWrites();
    File unknown = new File(series, "Twin.txt.duoreader");
    String other = "{\"duoreader\":999}";
    Files.write(unknown.toPath(), other.getBytes(StandardCharsets.UTF_8));
    visit(parent);
    check("Unknown metadata versions stay untouched",
        other.equals(new String(Files.readAllBytes(unknown.toPath()), StandardCharsets.UTF_8)));
  }

  private void provider(boolean readOnly, boolean corrupt) {
    Bundle options = new Bundle();
    options.putBoolean("readOnly", readOnly);
    options.putBoolean("corrupt", corrupt);
    app.getContentResolver().call(TestDocumentsProvider.AUTHORITY, "configure", null, options);
  }

  private void provider() throws Exception {
    provider(false, false);
    String root = DocumentsContract.buildTreeDocumentUri(TestDocumentsProvider.AUTHORITY, "root").toString();
    LibraryStorage storage = new LibraryStorage(app, root);
    Library.Entry folder = storage.create(root, "Portable-" + System.nanoTime(), DocumentFormat.TEXT, true);
    try {
      Library.Entry book = storage.create(folder.uri, "File", DocumentFormat.TEXT, false);
      visit(root);
      MetadataFiles files = new MetadataFiles(app, folder.uri);
      check("Provider sidecars are readable and excluded from the list",
          files.entries.size() == 1 && files.read("File.duoreader", "book").getInt("offset") == 0);
      ui(() -> app.setCollectionIcon(folder.uri, "planet"));
      app.metadata.awaitWrites();
      check("Provider icon saves are verified", files.read("folder.duoreader", "folder")
          .getString("icon").equals("planet"));
      provider(true, false);
      ui(() -> app.setCollectionIcon(folder.uri, "sun"));
      app.metadata.awaitWrites();
      check("Read-only provider keeps local progress without overwriting existing metadata",
          app.collectionIcon(folder.uri).equals("sun")
              && files.read("folder.duoreader", "folder").getString("icon").equals("planet"));
      provider(false, true);
      ui(() -> app.setCollectionIcon(folder.uri, "moon"));
      app.metadata.awaitWrites();
      check("A failed provider save retains existing metadata",
          files.read("folder.duoreader", "folder").getString("icon").equals("planet"));
      provider(false, false);
      ui(() -> app.metadata.browse(root));
      app.metadata.awaitWrites();
      check("Writable folders catch up from the private checkpoint",
          files.read("folder.duoreader", "folder").getString("icon").equals("moon"));
      check("Text content was not modified", TextDocument.load(app, book.uri).text.isEmpty());
    } finally {
      provider(false, false);
      storage.delete(root, folder);
    }
  }

  void exercise() throws Exception {
    String root = app.root;
    try {
      local();
      provider();
    } finally {
      ui(() -> app.setRoot(root));
    }
  }
}
