package io.duoreader;

import android.content.SharedPreferences;
import android.util.Log;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** The private preferences are the immediate checkpoint and the fallback for unavailable folders.
 * All document-provider access and reconciliation run off the main thread. */
final class PortableMetadata {
  private final ReaderApp app;
  private final ThreadPoolExecutor io = TaskExecutors.create("reader-metadata", 1);
  private final Set<String> pending = ConcurrentHashMap.newKeySet();
  private final Set<String> indexed = new HashSet<>();
  private volatile String root;
  private volatile boolean warned;

  PortableMetadata(ReaderApp app) {
    this.app = app;
  }

  void root(String uri) {
    root = uri;
    warned = false;
  }

  private void failed(Exception failure) {
    if (warned) return;
    warned = true;
    Log.w("DuoReader", "Portable metadata unavailable", failure);
    app.main.post(() -> {
      if (!app.closing && app.controls != null)
        app.controls.toast("Some reading data is only on this device. Check folder access and metadata.");
    });
  }

  private void enqueue(String key, Task task) {
    if (!pending.add(key)) return;
    io.execute(() -> {
      pending.remove(key);
      try {
        task.run();
      } catch (Exception failure) {
        failed(failure);
      }
    });
  }

  private interface Task {
    void run() throws Exception;
  }

  void awaitWrites() throws Exception {
    io.submit(() -> {}).get();
  }

  // A directory already carries its sidecars. A single book needs a verified copy before
  // removing its old record, including when a provider keeps the same URI on rename.
  final class BookFile {
    private final MetadataFiles source;
    private final String oldName;
    private final JSONObject record;

    BookFile(String directory, Library.Entry book) throws Exception {
      source = new MetadataFiles(app, directory);
      oldName = source.name(book);
      reconcile(source, book);
      record = source.read(oldName, "book");
    }

    void moved(String destination, Library.Entry book) {
      try {
        MetadataFiles target = new MetadataFiles(app, destination);
        String name = target.name(book);
        JSONObject existing = target.read(name, "book");
        if (existing != null) throw new IOException("Metadata already exists at destination");
        JSONObject value = snapshot(book, app.key(book.uri));
        target.write(name, value, null);
        deleted();
      } catch (Exception failure) {
        failed(failure);
      }
    }

    void deleted() {
      try {
        source.remove(oldName, record);
      } catch (Exception failure) {
        failed(failure);
      }
    }
  }

  BookFile beforeChange(String parent, Library.Entry entry) throws Exception {
    awaitWrites();
    if (entry.folder) return null;
    try {
      return new BookFile(parent, entry);
    } catch (Exception failure) {
      failed(failure);
      return null;
    }
  }

  void browse(String folder) {
    String library = root;
    if (library == null || folder == null) return;
    enqueue("browse:" + folder, () -> {
      if (!library.equals(root)) return;
      boolean first = indexed.add(library);
      boolean changed = false;
      ArrayDeque<String> folders = new ArrayDeque<>();
      folders.add(folder);
      if (first && !library.equals(folder)) folders.add(library);
      Set<String> visited = new HashSet<>();
      int remaining = 10000;
      while (!folders.isEmpty() && remaining > 0 && library.equals(root)) {
        String path = folders.removeFirst();
        if (!visited.add(path)) continue;
        try {
          MetadataFiles files = new MetadataFiles(app, path);
          if (!path.equals(library)) changed |= icon(files, path);
          for (Library.Entry entry : files.entries) {
            if (--remaining < 0 || !library.equals(root)) break;
            try {
              if (entry.folder) {
                if (first) folders.addLast(entry.uri);
                else changed |= icon(new MetadataFiles(app, entry.uri), entry.uri);
              } else {
                if (entry.uri.equals(app.prefs.getString("lastUri", ""))
                    && !path.equals(app.prefs.getString("lastParent", ""))) {
                  app.prefs.edit().putString("lastParent", path).apply();
                  app.main.post(() -> {
                    if (app.current != null && entry.uri.equals(app.current.uri))
                      app.current.parent = path;
                  });
                }
                changed |= reconcile(files, entry);
              }
            } catch (Exception failure) {
              failed(failure);
            }
          }
        } catch (Exception failure) {
          failed(failure);
        }
      }
      if (changed) app.main.post(() -> {
        if (app.closing || !app.mode.equals("library")) return;
        if (app.librarySort == LibrarySort.OPENED && !app.busy && !app.loadingFolder)
          app.loadFolder(app.folder);
        else app.changed();
      });
    });
  }

  void saveIcon(String uri) {
    enqueue("icon:" + uri, () -> icon(new MetadataFiles(app, uri), uri));
  }

  private boolean icon(MetadataFiles files, String uri) throws Exception {
    SharedPreferences prefs = app.collectionPrefs;
    String key = "icon." + Library.id(uri);
    JSONObject file = files.read(MetadataFiles.FOLDER, "folder");
    String id = prefs.getString(key, null);
    long local = prefs.getLong(key + ".updated", 0);
    if (file != null) {
      long remote = file.getLong("updated");
      String stored = file.getString("icon");
      if (stored.length() > 100) throw new IOException("Invalid icon");
      if (id == null || remote > local) {
        // Retain unknown IDs for a newer app. CollectionIcons supplies the display fallback.
        if (id == null && stored.equals("folder") && remote == 0) return false;
        prefs.edit().putString(key, stored).putLong(key + ".updated", remote).apply();
        return true;
      }
      if (id.equals(stored) && local == remote) return false;
    }
    JSONObject value = header("folder", local).put("icon", id == null ? "folder" : id);
    files.write(MetadataFiles.FOLDER, value, file);
    return false;
  }

  void saveBook(Library.Entry entry) {
    if (entry.parent == null) return;
    enqueue("book:" + entry.uri, () -> syncBook(entry));
  }

  // Called on the open worker before reading a chapter, comic index or text cursor.
  void restore(Library.Entry entry) {
    if (entry.parent == null) return;
    try {
      syncBook(entry);
    } catch (Exception failure) {
      failed(failure);
    }
  }

  private synchronized void syncBook(Library.Entry book) throws Exception {
    MetadataFiles files = new MetadataFiles(app, book.parent);
    for (Library.Entry entry : files.entries) {
      if (!entry.folder && entry.uri.equals(book.uri)) {
        reconcile(files, entry);
        return;
      }
    }
  }

  private static JSONObject header(String kind, long updated) throws Exception {
    return new JSONObject().put("duoreader", 1).put("kind", kind).put("updated", updated);
  }

  private JSONObject snapshot(Library.Entry entry, String key) throws Exception {
    SharedPreferences prefs = app.prefs;
    return header("book", prefs.getLong(key + "updated", 0))
        .put("file", entry.name)
        .put("title", prefs.getString(key + "title", entry.title))
        .put("useFilename", prefs.getBoolean(key + "useFilename", false))
        .put("lastOpened", prefs.getLong(key + "lastOpened", 0))
        .put("chapter", prefs.getInt(key + "chapter", 0))
        .put("offset", prefs.getInt(key + "offset", 0))
        .put("comicPage", prefs.getInt(key + "comicPage", 0))
        .put("percent", prefs.getInt(key + "percent", 0))
        .put("marks", new JSONArray(prefs.getString(key + "marks", "[]")));
  }

  private static void validate(JSONObject record) throws Exception {
    for (String field : new String[] {"chapter", "offset", "comicPage", "percent"}) {
      long value = record.getLong(field);
      if (value < 0 || value > (field.equals("percent") ? 100 : Integer.MAX_VALUE))
        throw new IOException("Invalid position");
    }
    if (record.getLong("lastOpened") < 0 || record.getString("title").length() > 16384)
      throw new IOException("Invalid book information");
    JSONArray marks = record.getJSONArray("marks");
    if (marks.length() > 10000) throw new IOException("Too many annotations");
    for (int i = 0; i < marks.length(); i++) {
      JSONObject m = marks.getJSONObject(i);
      String kind = m.getString("kind");
      if (!(kind.equals("bookmark") || kind.equals("note") || kind.equals("highlight"))
          || m.getInt("chapter") < 0 || m.getInt("start") < 0
          || m.getInt("end") < m.getInt("start")) throw new IOException("Invalid annotation");
    }
  }

  private synchronized boolean reconcile(MetadataFiles files, Library.Entry entry) throws Exception {
    String name = files.name(entry);
    JSONObject data = files.read(name, "book");
    SharedPreferences prefs = app.prefs;
    String key = app.key(entry.uri);
    if (data != null) {
      validate(data);
      if (!entry.name.equals(data.getString("file")))
        throw new IOException("Metadata belongs to a different file");
      long remote = data.getLong("updated");
      long local = prefs.getLong(key + "updated", 0);
      if (remote > local || !prefs.contains(key + "chapter") &&
          (data.getLong("lastOpened") > 0 || data.getJSONArray("marks").length() > 0)) {
        prefs.edit().putString(key + "uri", entry.uri)
            .putString(key + "title", data.getString("title"))
            .putBoolean(key + "useFilename", data.optBoolean("useFilename"))
            .putLong(key + "lastOpened", data.getLong("lastOpened"))
            .putLong(key + "updated", remote)
            .putInt(key + "chapter", data.getInt("chapter"))
            .putInt(key + "offset", data.getInt("offset"))
            .putInt(key + "percent", data.getInt("percent"))
            .putInt(key + "comicPage", data.getInt("comicPage"))
            .putString(key + "marks", data.getJSONArray("marks").toString()).apply();
        return true;
      }
      if (local == remote && (local > 0 || !prefs.contains(key + "chapter"))) return false;
    }
    if (!prefs.contains(key + "updated") && prefs.contains(key + "chapter"))
      prefs.edit().putLong(key + "updated", System.currentTimeMillis()).apply();
    files.write(name, snapshot(entry, key), data);
    return false;
  }
}
