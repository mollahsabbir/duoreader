package io.duoreader;

import android.database.ContentObserver;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.FileObserver;
import android.provider.DocumentsContract;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;

/** Observe only the visible directory. Some document providers never send notifications. */
final class LibraryWatch {
  private final ReaderApp app;
  private final ThreadPoolExecutor worker = TaskExecutors.create("reader-watch", 1);
  private final Runnable check = this::check;
  private String watched;
  private FileObserver files;
  private ContentObserver documents;
  private Future<?> pending;
  private CancellationSignal signal;
  private boolean visible, dirty;

  LibraryWatch(ReaderApp app) {
    this.app = app;
  }

  void visible(boolean foreground) {
    if (visible == foreground) return;
    visible = foreground;
    update();
    if (visible && watched != null && !app.loadingFolder) schedule(100);
  }

  void update() {
    String target = visible && !app.closing && app.mode.equals("library") ? app.folder : null;
    if (java.util.Objects.equals(target, watched)) return;
    if (files != null) files.stopWatching();
    if (documents != null) app.getContentResolver().unregisterContentObserver(documents);
    files = null;
    documents = null;
    if (signal != null) signal.cancel();
    TaskExecutors.cancel(pending, worker);
    signal = null;
    dirty = false;
    app.main.removeCallbacks(check);
    watched = target;
    if (target == null) return;
    Uri uri = Uri.parse(target);
    if ("file".equals(uri.getScheme())) {
      files = new FileObserver(uri.getPath(), FileObserver.CREATE | FileObserver.CLOSE_WRITE
          | FileObserver.DELETE | FileObserver.MOVED_FROM | FileObserver.MOVED_TO
          | FileObserver.DELETE_SELF | FileObserver.MOVE_SELF | FileObserver.ATTRIB) {
        public void onEvent(int event, String path) {
          if (path == null || !path.startsWith(".") && !path.endsWith(".duoreader"))
            app.main.post(() -> notifyChange(target));
        }
      };
      files.startWatching();
    } else {
      documents = new ContentObserver(app.main) {
        public void onChange(boolean self) {
          notifyChange(target);
        }
      };
      try {
        String id = DocumentsContract.isDocumentUri(app, uri)
            ? DocumentsContract.getDocumentId(uri) : DocumentsContract.getTreeDocumentId(uri);
        app.getContentResolver().registerContentObserver(
            DocumentsContract.buildChildDocumentsUriUsingTree(uri, id), true, documents);
        app.getContentResolver().registerContentObserver(
            DocumentsContract.buildChildDocumentsUri(uri.getAuthority(), id), true, documents);
      } catch (RuntimeException unavailable) {
        // Revoked grants and providers without notifications use the same foreground recheck.
      }
      schedule(10000);
    }
  }

  private void notifyChange(String target) {
    if (!target.equals(watched)) return;
    if (signal != null) dirty = true;
    else schedule(350);
  }

  private void schedule(long delay) {
    app.main.removeCallbacks(check);
    app.main.postDelayed(check, delay);
  }

  private void check() {
    if (watched == null || signal != null) return;
    if (app.busy || app.loadingFolder || app.controls != null && app.controls.dialog != null) {
      schedule(800);
      return;
    }
    String target = watched;
    int generation = app.folderGeneration;
    LibrarySort sort = app.librarySort;
    List<Library.Entry> previous = app.entries;
    CancellationSignal request = new CancellationSignal();
    signal = request;
    pending = worker.submit(() -> {
      boolean different;
      try {
        different = !same(previous, Library.list(app, target, request, sort));
      } catch (Exception unavailable) {
        different = !previous.isEmpty();
      }
      final boolean reload = different;
      app.main.post(() -> {
        if (signal != request) return;
        signal = null;
        boolean retry = dirty;
        dirty = false;
        if (generation == app.folderGeneration && reload) {
          if (app.busy || app.controls != null && app.controls.dialog != null) retry = true;
          else app.loadFolder(target);
        }
        if (retry || documents != null) schedule(retry ? 500 : 10000);
      });
    });
  }

  private static boolean same(List<Library.Entry> a, List<Library.Entry> b) {
    if (a.size() != b.size()) return false;
    for (int i = 0; i < a.size(); i++) {
      Library.Entry old = a.get(i), item = b.get(i);
      if (!old.uri.equals(item.uri) || !old.name.equals(item.name) || old.folder != item.folder
          || old.modified != item.modified || old.size != item.size) return false;
    }
    return true;
  }
}
