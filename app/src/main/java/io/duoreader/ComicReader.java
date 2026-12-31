package io.duoreader;

import android.graphics.Bitmap;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;
import org.json.JSONArray;

/** Two consecutive comic pages, one decode worker, and a byte-budgeted decoded-page cache. */
public final class ComicReader {
  private final ReaderApp app;
  private final ThreadPoolExecutor decoder = TaskExecutors.create("reader-comics", 1);
  private final LruCache<String, Bitmap> cache =
      new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        protected int sizeOf(String key, Bitmap bitmap) {
          return bitmap.getAllocationByteCount();
        }
      };
  private ComicArchive archive;
  private ReadingScreens screens = ReadingScreens.BOTH;
  private boolean smallFirst;
  final ComicTurn transition;
  private Library.Entry entry;
  private Future<?> decodeTask;
  private int generation,
      index,
      upperWidth = 1080,
      upperHeight = 1920,
      lowerWidth = 960,
      lowerHeight = 1280;
  private Bitmap upper, lower;
  private boolean upperDetail, lowerDetail;
  private String upperError = "", lowerError = "";
  private ComicView upperView, lowerView;
  private MainActivity upperOwner;
  private LinearLayout overlay;
  private TextView status;
  private boolean controlsFocused;
  private final Runnable hideControls =
      () -> {
        controlsFocused = false;
        if (overlay != null) overlay.setVisibility(View.GONE);
      };

  ComicReader(ReaderApp app) {
    this.app = app;
    transition = new ComicTurn(app, this::invalidatePages);
  }

  boolean active() {
    return archive != null
        && entry != null
        && app.current != null
        && entry.uri.equals(app.current.uri);
  }

  public int index() {
    return index;
  }

  int progress() {
    if (archive == null) return 0;
    int count = archive.names.size();
    return index + (screens.single() ? 1 : 2) >= count
        ? 100 : Math.min(99, Math.round(100f * index / (count - 1)));
  }

  Future<?> open(Library.Entry opened, int openGeneration) {
    return app.worker.submit(
        () -> {
          ComicArchive candidate = null;
          try {
            app.metadata.restore(opened);
            JSONArray restoredMarks = app.readMarks(opened);
            File file =
                EpubCache.resolve(
                    app,
                    opened.uri,
                    opened.modified,
                    opened.size,
                    2L * 1024 * 1024 * 1024,
                    "comic");
            candidate = ComicArchive.open(file, DocumentFormat.of(opened.name), app.getCacheDir());
            ComicArchive result = candidate;
            candidate = null;
            app.main.post(
                () -> {
                  if (openGeneration != app.openGeneration || app.closing) {
                    decoder.execute(() -> close(result));
                    return;
                  }
                  app.save();
                  clear();
                  app.editor.clear();
                  if (app.book != null) {
                    try {
                      app.book.close();
                    } catch (IOException ignored) {
                    }
                    app.book = null;
                  }
                  archive = result;
                  screens = app.screens;
                  smallFirst = screens.smallFirst(app.rotation);
                  entry = opened;
                  index =
                      Math.max(
                          0,
                          Math.min(
                              result.names.size() - 1,
                              app.prefs.getInt(app.key(opened.uri) + "comicPage", 0)));
                  app.current = opened;
                  app.position = new ReaderApp.Location(0, 0);
                  app.selected = opened;
                  app.mode = "comic";
                  app.busy = false;
                  app.restoring = false;
                  app.resumePending = false;
                  app.topPage = app.bottomPage = null;
                  app.marks = restoredMarks;
                  app.save();
                  app.changed();
                  request();
                });
          } catch (Exception error) {
            if (candidate != null) close(candidate);
            app.main.post(() -> app.openFailed(openGeneration, error));
          }
        });
  }

  private static void close(ComicArchive archive) {
    try {
      archive.close();
    } catch (IOException ignored) {
    }
  }

  void clear() {
    transition.cancel();
    controlsFocused = false;
    ++generation;
    TaskExecutors.cancel(decodeTask, decoder);
    app.main.removeCallbacks(hideControls);
    ComicArchive previous = archive;
    archive = null;
    entry = null;
    upper = lower = null;
    upperDetail = lowerDetail = false;
    cache.evictAll();
    upperView = lowerView = null;
    upperOwner = null;
    overlay = null;
    status = null;
    if (previous != null) decoder.execute(() -> close(previous));
  }

  Bitmap page(boolean lower) {
    return lower ? this.lower : upper;
  }

  private int number(boolean lower) {
    return index + (!screens.single() && lower != smallFirst ? 1 : 0);
  }

  String message(boolean lower) {
    if (archive == null || number(lower) >= archive.names.size()) return "End of comic";
    String error = lower ? lowerError : upperError;
    return error.isEmpty() ? "Loading page…" : error;
  }

  String label(boolean lower) {
    return archive == null || !screens.showsPage(lower) || number(lower) >= archive.names.size()
        ? ""
        : (number(lower) + 1) + " / " + archive.names.size();
  }

  void dimensions(boolean lower, int width, int height) {
    if (width < 1 || height < 1) return;
    if (lower) {
      if (lowerWidth == width && lowerHeight == height) return;
      lowerWidth = width;
      lowerHeight = height;
    } else {
      if (upperWidth == width && upperHeight == height) return;
      upperWidth = width;
      upperHeight = height;
    }
    request();
  }

  void requestDetail(boolean lower) {
    if (lower ? lowerDetail : upperDetail) return;
    if (page(lower) == null) return;
    if (lower) lowerDetail = true;
    else upperDetail = true;
    request();
  }

  private String key(int page, int width, int height, boolean detail) {
    return page + ":" + width + ":" + height + ":" + detail;
  }

  private void request() {
    if (archive == null || !app.mode.equals("comic")) return;
    int token = ++generation,
        page = number(false), second = number(true),
        uw = upperWidth,
        uh = upperHeight,
        lw = lowerWidth,
        lh = lowerHeight;
    ComicArchive document = archive;
    ReadingScreens layout = screens;
    boolean detailUpper = upperDetail, detailLower = lowerDetail;
    TaskExecutors.cancel(decodeTask, decoder);
    Bitmap cachedUpper = layout.showsPage(false) ? cache.get(key(page, uw, uh, detailUpper)) : null;
    Bitmap cachedLower = layout.showsPage(true) ? cache.get(key(second, lw, lh, detailLower)) : null;
    if (cachedUpper != null) upper = cachedUpper;
    if (cachedLower != null) lower = cachedLower;
    Bitmap previewUpper = upper, previewLower = lower;
    upperError = lowerError = "";
    refresh();
    decodeTask =
        decoder.submit(
            () -> {
              for (int side = 0; side < 2; side++) {
                if (Thread.currentThread().isInterrupted()) return;
                if (!layout.showsPage(side == 1)) continue;
                int number = side == 0 ? page : second;
                int width = side == 0 ? uw : lw, height = side == 0 ? uh : lh;
                if (number >= document.names.size()) continue;
                boolean detail = side == 0 ? detailUpper : detailLower;
                Bitmap preview = side == 0 ? previewUpper : previewLower;
                String key = key(number, width, height, detail);
                Bitmap cached = cache.get(key);
                Bitmap decoded = cached;
                String failure = "";
                try {
                  if (decoded == null) decoded = document.decode(number, width, height, detail, preview);
                } catch (IOException error) {
                  failure = error.getMessage();
                }
                Bitmap result = decoded;
                String error = failure;
                boolean lower = side == 1;
                app.main.post(
                    () -> {
                      if (token != generation || document != archive || app.closing) return;
                      if (result != null) cache.put(key, result);
                      if (lower) {
                        if (result != null) this.lower = result;
                        lowerError = error;
                      } else {
                        if (result != null) upper = result;
                        upperError = error;
                      }
                      refresh();
                    });
              }
            });
  }

  void invalidatePages() {
    if (upperView != null) upperView.invalidate();
    if (lowerView != null) lowerView.invalidate();
  }

  private boolean ready(boolean lower) {
    return !screens.showsPage(lower) || number(lower) >= archive.names.size() || page(lower) != null;
  }

  private void refresh() {
    if (archive != null && ready(false) && ready(true)) transition.ready();
    if (!upperError.isEmpty() || !lowerError.isEmpty()) transition.cancel();
    invalidatePages();
    if (status != null) status.setText(entry == null ? "" : entry.name + " · "
        + label(smallFirst));
  }

  View primary(MainActivity owner) {
    if (upperView == null || upperOwner != owner) {
      upperOwner = owner;
      upperView = new ComicView(owner, app, false);
      upperView.post(this::request);
    }
    return upperView;
  }

  void buildControls(ReaderUi ui) {
    controlsFocused = false;
    lowerView = null;
    if (screens.showsPage(true)) {
      lowerView = new ComicView(ui.activity, app, true);
      ui.root.addView(lowerView, new FrameLayout.LayoutParams(-1, -1));
    }
    overlay = ui.column();
    overlay.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
    overlay.setBackground(ui.shape(ui.translucent(ui.shell(), 235), ui.line(), 1));
    LinearLayout top = ui.row();
    ui.addWeighted(top, ui.libraryExit());
    ui.addWeighted(top, ui.toolButton("Pages", this::pages));
    ui.addWeighted(top, ui.toolButton("Menu", this::menu));
    overlay.addView(top);
    status = ui.text("", 12, ui.ink());
    overlay.addView(status);
    LinearLayout navigation = ui.row();
    ui.addWeighted(navigation, ui.button("Previous", () -> turn(-1)));
    ui.addWeighted(navigation, ui.button("Next", () -> turn(1)));
    overlay.addView(navigation);
    ui.root.addView(overlay, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    refresh();
    if (screens == ReadingScreens.LARGE) hideControls.run();
    else scheduleHide();
  }

  void scheduleHide() {
    app.main.removeCallbacks(hideControls);
    app.main.postDelayed(hideControls, 4000);
  }

  void toggleControls() {
    if (overlay == null) return;
    if (overlay.getVisibility() == View.VISIBLE) closeControls();
    else {
      overlay.setVisibility(View.VISIBLE);
      scheduleHide();
    }
  }

  void turn(int direction) {
    if (archive == null || !app.mode.equals("comic")) return;
    int next = Math.max(0, index + direction * screens.step(app.stackedReading));
    if (next < archive.names.size() && next != index) {
      app.opening.stop();
      transition.cancel();
      if (app.motionEnabled() && ready(false) && ready(true)
          && (upperView == null || upperView.viewport.zoom == 1)
          && (lowerView == null || lowerView.viewport.zoom == 1))
        transition.begin(upper, lower, direction);
      goTo(next);
    }
  }

  private void goTo(int next) {
    if (next == index) return;
    // Keep the overlapping scan visible while the decoder fits it to its new display.
    int shift = smallFirst ? index - next : next - index;
    Bitmap nextUpper = !screens.single() && shift == 1 ? lower : null;
    lower = !screens.single() && shift == -1 ? upper : null;
    upper = nextUpper;
    upperDetail = lowerDetail = false;
    resetZoom();
    index = next;
    if (app.readingIndex != null) app.readingIndex.refresh();
    app.save();
    request();
    scheduleHide();
  }

  int pageCount() {
    return archive == null ? 0 : archive.names.size();
  }

  void jumpToPage(int page) {
    if (page < 0 || page >= pageCount() || !app.mode.equals("comic")) return;
    transition.cancel();
    closeControls();
    goTo(page);
  }

  void pages() {
    transition.cancel();
    ReaderUi ui = app.controls;
    ui.keyboard(
        "Go to comic page",
        Integer.toString(index + 1),
        "Go",
        value -> {
          try {
            int page = Integer.parseInt(value.trim()) - 1;
            if (page < 0 || page >= archive.names.size()) throw new NumberFormatException();
            goTo(page);
          } catch (NumberFormatException error) {
            ui.message("Page number", "Enter a page from 1 to " + archive.names.size());
          }
        });
  }

  void menu() {
    ReaderUi ui = app.controls;
    LinearLayout body = ui.column();
    ui.indexOption(body);
    boolean marked = app.bookmarkedAt(new ReaderApp.Location(0, index));
    ui.menuAction(body, (marked ? "Remove bookmark · page " : "Bookmark page ") + (index + 1),
        app::bookmark);
    ui.option(body, "Screen layout", ui::screenLayout);
    ui.option(body, "Reading buttons", ui::keybindings);
    ui.option(
        body,
        "Page color",
        () -> {
          app.paper = (app.paper + 1) % ReaderApp.PAPER_COLORS.length;
          app.appearance();
          refresh();
        });
    ui.option(body, "Preferences", ui::preferences);
    ui.option(body, "Close app", app::close);
    ui.showDialog("Comic", body);
  }

  void focusControls() {
    if (overlay == null) return;
    overlay.setVisibility(View.VISIBLE);
    View pages = app.controls.findButton(overlay, "Pages");
    if (pages != null) pages.requestFocusFromTouch();
    controlsFocused = true;
    scheduleHide();
  }

  void resetZoom() {
    if (upperView != null) upperView.resetViewport();
    if (lowerView != null) lowerView.resetViewport();
  }

  boolean focused() {
    return controlsFocused && overlay != null && overlay.getVisibility() == View.VISIBLE;
  }

  void closeControls() {
    app.main.removeCallbacks(hideControls);
    hideControls.run();
  }

  void resume() {
    layoutChanged();
  }

  void layoutChanged() {
    transition.cancel();
    if (screens != app.screens || smallFirst != app.screens.smallFirst(app.rotation)) {
      // Match by scan number, even when a 180° rotation swaps the two displays.
      Bitmap first = smallFirst ? lower : upper;
      Bitmap second = screens.single() ? null : smallFirst ? upper : lower;
      screens = app.screens;
      smallFirst = screens.smallFirst(app.rotation);
      upper = screens.showsPage(false) ? (smallFirst ? second : first) : null;
      lower = screens.showsPage(true) ? (smallFirst ? first : second) : null;
      upperDetail = lowerDetail = false;
      resetZoom();
    }
    request();
  }

  void suspend() {
    transition.cancel();
    closeControls();
    ++generation;
    TaskExecutors.cancel(decodeTask, decoder);
    app.main.removeCallbacks(hideControls);
  }

  void trim() {
    transition.cancel();
    cache.evictAll();
  }

  static Bitmap cover(ReaderApp app, Library.Entry entry, int size) throws IOException {
    File file =
        EpubCache.resolve(
            app, entry.uri, entry.modified, entry.size, 2L * 1024 * 1024 * 1024, "comic");
    try (ComicArchive archive =
        ComicArchive.open(file, DocumentFormat.of(entry.name), app.getCacheDir())) {
      Bitmap bitmap = archive.decode(0, size, size * 2, size > 512, null);
      float scale = Math.min(1, Math.min(size / (float) bitmap.getWidth(),
          size * 2f / bitmap.getHeight()));
      if (scale == 1) return bitmap;
      Bitmap resized =
          Bitmap.createScaledBitmap(
              bitmap,
              Math.max(1, Math.round(bitmap.getWidth() * scale)),
              Math.max(1, Math.round(bitmap.getHeight() * scale)),
              true);
      if (resized != bitmap) bitmap.recycle();
      return resized;
    }
  }
}
