package io.duoreader;

import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.ThreadPoolExecutor;

/** Library actions and destination navigation live outside the reader/editor UI. */
public final class LibraryManager {
  private final ReaderApp app;
  private final ThreadPoolExecutor worker = TaskExecutors.create("reader-library-writes", 1);
  private boolean working;

  LibraryManager(ReaderApp app) {
    this.app = app;
  }

  private ReaderUi ui() {
    return app.controls;
  }

  boolean isWorking() {
    return working;
  }

  public void createMenu() {
    ui().menu(
            "Create in " + app.folderLabel(),
            new String[] {"Import files…", "New collection", "New TXT file", "New Markdown file"},
            index -> {
              if (index == 0) {
                if (app.bottom != null) app.bottom.importFiles();
                return;
              }
              String parent = app.folder;
              ui().keyboard(
                      index == 1 ? "Collection name" : "Document name",
                      "",
                      "Create",
                      name ->
                          perform(
                              "Create",
                              () -> {
                                Library.Entry created =
                                    new LibraryStorage(app, app.root)
                                        .create(
                                            parent,
                                            name,
                                            index == 3
                                                ? DocumentFormat.MARKDOWN
                                                : DocumentFormat.TEXT,
                                            index == 1);
                                return () -> {
                                  selectOnReload(parent, created);
                                };
                              }));
            });
  }

  public void manage(Library.Entry entry) {
    if (entry == null) {
      createMenu();
      return;
    }
    String parent = app.folder;
    LinearLayout body = ui().column();
    String base = entry.folder ? entry.name : entry.name.substring(0, entry.name.lastIndexOf('.'));
    ui().option(body, "Rename…", () ->
        ui().keyboard(entry.folder ? "Rename collection" : "Rename file", base, "Rename",
            value -> relocate(entry, parent, parent, value)));
    ui().option(
            body,
            "Move to collection…",
            () -> destinations(entry, parent, app.root, new ArrayDeque<>()));
    ui().option(
            body,
            entry.folder ? "Change collection icon" : "Open",
            () -> {
              ui().dialog.dismiss();
              if (entry.folder) {
                app.selectEntry(entry);
                ui().collectionIcon();
              } else app.enter(entry);
            });
    ui().option(
            body,
            entry.folder ? "Delete collection…" : "Delete file…",
            () ->
                ui().menu(
                        entry.folder ? "Delete collection and all contents?" : "Delete this file?",
                        new String[] {
                          "Keep " + entry.name,
                          "Delete "
                              + entry.name
                              + (entry.folder ? " and everything inside" : " from storage")
                        },
                        choice -> {
                          if (choice == 1)
                            perform(
                                "Delete",
                                () -> {
                                  LibraryStorage storage = new LibraryStorage(app, app.root);
                                  Map<String, String> before = descendants(entry);
                                  app.editor.awaitWrites();
                                  PortableMetadata.BookFile file = app.metadata.beforeChange(parent, entry);
                                  storage.delete(parent, entry);
                                  if (file != null) file.deleted();
                                  return () -> {
                                    if (app.current != null
                                        && before.containsValue(app.current.uri))
                                      releaseCurrent(true);
                                    if (!app.closing && app.folder.equals(parent))
                                      app.loadFolder(parent);
                                  };
                                });
                        }));
    ui().showDialog(entry.name, body);
  }

  void importFiles(String root, String parent, ArrayList<Uri> sources) {
    if (sources.isEmpty()) return;
    perform(
        "Import",
        () -> {
          LibraryImporter.Result result =
              LibraryImporter.copy(
                  app,
                  root,
                  parent,
                  sources,
                  text ->
                      app.main.post(
                          () -> {
                            if (!app.closing) {
                              app.status = text;
                              app.changed();
                            }
                          }));
          return () -> {
            if (result.last != null) selectOnReload(parent, result.last);
            if (!app.closing && ui() != null) ui().message("Import complete", result.summary());
          };
        });
  }

  private void destinations(
      Library.Entry source, String originalParent, String destination, ArrayDeque<String> parents) {
    if (working) return;
    perform(
        "List destinations",
        () -> {
          ArrayList<Library.Entry> entries = Library.list(app, destination);
          return () -> {
            if (app.closing || ui() == null) return;
            LinearLayout body = ui().column();
            ui().option(
                    body,
                    "Move here",
                    () -> {
                      ui().dialog.dismiss();
                      relocate(source, originalParent, destination, null);
                    });
            if (!parents.isEmpty())
              ui().option(
                      body,
                      "Parent collection",
                      () -> {
                        ArrayDeque<String> next = new ArrayDeque<>(parents);
                        String parent = next.removeLast();
                        destinations(source, originalParent, parent, next);
                      });
            for (Library.Entry entry : entries)
              if (entry.folder && !entry.uri.equals(source.uri))
                ui().option(
                        body,
                        entry.name + "  ›",
                        () -> {
                          if (parents.size() >= 64) {
                            ui().toast("Collection nesting limit reached");
                            return;
                          }
                          ArrayDeque<String> next = new ArrayDeque<>(parents);
                          next.addLast(destination);
                          destinations(source, originalParent, entry.uri, next);
                        });
            ui().showDialog("Choose destination", body);
          };
        });
  }

  private void relocate(Library.Entry source, String parent, String destination, String name) {
    String root = app.root;
    String lastUri = app.prefs.getString("lastUri", "");
    String lastName = app.prefs.getString("lastName", "");
    String lastParent = app.prefs.getString("lastParent", parent);
    perform(name == null ? "Move" : "Rename", () -> {
      LibraryStorage storage = new LibraryStorage(app, root);
      Map<String, String> before = descendants(source);
      app.editor.awaitWrites();
      PortableMetadata.BookFile file = app.metadata.beforeChange(parent, source);
      Library.Entry moved = name == null
          ? storage.move(parent, source, destination)
          : storage.rename(parent, source, name);
      Map<String, String> after = descendants(moved);
      moved.parent = destination;
      SharedPreferences.Editor icons = app.collectionPrefs.edit();
      String relocatedLast = null;
      String relocatedParent = lastUri.equals(source.uri) ? destination : lastParent;
      for (Map.Entry<String, String> item : before.entrySet()) {
        String oldUri = item.getValue(), newUri = after.get(item.getKey());
        if (newUri == null) continue;
        if (oldUri.equals(lastUri)) relocatedLast = newUri;
        if (oldUri.equals(lastParent)) relocatedParent = newUri;
        if (oldUri.equals(newUri)) continue;
        app.stateStore.relocate(oldUri, newUri);
        String icon = app.collectionPrefs.getString("icon." + Library.id(oldUri), null);
        if (icon != null) {
          String newIcon = "icon." + Library.id(newUri);
          long updated = app.collectionPrefs.getLong("icon." + Library.id(oldUri) + ".updated", 0);
          icons.putString(newIcon, icon).putLong(newIcon + ".updated", updated);
        }
        File draft = new File(app.getFilesDir(), "draft-" + Library.id(oldUri) + ".json");
        if (draft.isFile()) {
          File target = new File(app.getFilesDir(), "draft-" + Library.id(newUri) + ".json");
          if (target.exists() || !draft.renameTo(target))
            throw new IOException("The document moved but its draft is still under its previous location");
        }
      }
      if (!icons.commit()) throw new IOException("Could not save the relocated collection icons");
      if (!moved.folder && !source.name.equals(moved.name))
        app.prefs.edit().putBoolean(app.key(moved.uri) + "useFilename", true)
            .putLong(app.key(moved.uri) + "updated", System.currentTimeMillis()).commit();
      if (file != null && (!source.name.equals(moved.name) || !parent.equals(destination)))
        file.moved(destination, moved);
      String next = relocatedLast;
      String nextParent = relocatedParent;
      return () -> {
        if (next != null && lastUri.equals(app.prefs.getString("lastUri", ""))) {
          if (app.current != null && lastUri.equals(app.current.uri)) releaseCurrent(false);
          app.prefs.edit().putString("lastUri", next)
              .putString("lastParent", nextParent)
              .putString("lastName", lastUri.equals(source.uri) ? moved.name : lastName)
              .putLong("lastModified", 0).putLong("lastSize", 0).commit();
        }
        if (name != null) selectOnReload(parent, moved);
        else if (!app.closing && app.folder.equals(parent)) app.loadFolder(parent);
      };
    });
  }

  private Map<String, String> descendants(Library.Entry root) throws Exception {
    LinkedHashMap<String, String> result = new LinkedHashMap<>();
    result.put("", root.uri);
    ArrayDeque<Library.Entry> pending = new ArrayDeque<>();
    ArrayDeque<String> paths = new ArrayDeque<>();
    if (root.folder) {
      pending.add(root);
      paths.add("");
    }
    HashSet<String> seen = new HashSet<>();
    while (!pending.isEmpty()) {
      Library.Entry parent = pending.removeFirst();
      String prefix = paths.removeFirst();
      if (!seen.add(parent.uri)) throw new IOException("Cyclic collection structure");
      for (Library.Entry child : Library.list(app, parent.uri)) {
        String path = prefix + '\0' + child.name;
        result.put(path, child.uri);
        if (result.size() > 10000 || path.length() > 16384)
          throw new IOException("Manage this large collection using Android’s file manager");
        if (child.folder) {
          pending.addLast(child);
          paths.addLast(path);
        }
      }
    }
    return result;
  }

  private void releaseCurrent(boolean forget) {
    app.save();
    app.editor.clear();
    app.comics.clear();
    if (app.book != null) {
      try {
        app.book.close();
      } catch (IOException ignored) {
      }
      app.book = null;
    }
    app.current = null;
    app.topPage = app.bottomPage = null;
    app.mode = "library";
    if (forget)
      app.prefs.edit().remove("lastUri").remove("lastName").putBoolean("reading", false).commit();
  }

  private void selectOnReload(String parent, Library.Entry entry) {
    app.browserPrefs.edit().putString("selected." + Library.id(parent), entry.uri).commit();
    if (!app.closing && app.folder.equals(parent)) {
      app.selected = null;
      app.loadFolder(parent);
    }
  }

  private interface Operation {
    Runnable run() throws Exception;
  }

  private void perform(String name, Operation operation) {
    if (working || app.busy || app.loadingFolder) {
      ui().toast("Wait for the current library operation");
      return;
    }
    working = true;
    app.busy = true;
    app.save();
    app.libraryRepository.cancelRequests();
    app.changed();
    worker.execute(
        () -> {
          try {
            Runnable finished = operation.run();
            app.main.post(
                () -> {
                  working = false;
                  app.busy = false;
                  finished.run();
                  if (!app.closing) app.changed();
                });
          } catch (Exception error) {
            app.main.post(
                () -> {
                  working = false;
                  app.busy = false;
                  if (app.closing) return;
                  app.changed();
                  ui().message(
                          name + " failed",
                          error instanceof SecurityException
                              ? "Write access is missing. Choose the same folder again in"
                                  + " Preferences to grant access."
                              : error.getMessage() == null ? error.toString() : error.getMessage());
                });
          }
        });
  }
}
