package io.duoreader;

import android.app.Activity;
import android.graphics.*;
import android.net.Uri;
import android.os.SystemClock;
import android.view.*;
import java.io.*;
import java.util.zip.*;

public final class ComicZoomTests extends FeatureTest {
  private ComicView upper, lower;
  private long downTime;

  private File fixture() throws IOException {
    File file = new File(TestComics.directory(app), "Zoom.cbz");
    try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
      for (int i = 0; i < 4; i++) {
        zip.putNextEntry(new ZipEntry("panel" + i + ".png"));
        zip.write(i == 0 ? TestComics.image(0xff336699, 1536, 2048)
            : TestComics.image(0xff337744 + i));
        zip.closeEntry();
      }
    }
    return file;
  }

  // Dispatch through the activity window, including its rotation and overlay hit testing.
  private void touch(ComicView view, int action, float y, float... xs) {
    Activity owner = view == upper ? app.top : app.bottom;
    if (action == MotionEvent.ACTION_DOWN) downTime = SystemClock.uptimeMillis();
    MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[xs.length];
    MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[xs.length];
    for (int i = 0; i < xs.length; i++) {
      properties[i] = new MotionEvent.PointerProperties();
      properties[i].id = i;
      properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
      int[] point = ScreenCoordinates.point(view, xs[i] * view.getWidth(), y * view.getHeight());
      coords[i] = new MotionEvent.PointerCoords();
      coords[i].x = point[0];
      coords[i].y = point[1];
      coords[i].pressure = coords[i].size = 1;
    }
    MotionEvent event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, xs.length,
        properties, coords, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
    owner.dispatchTouchEvent(event);
    event.recycle();
  }

  private void pinch(ComicView view, float from, float to) {
    ui(() -> {
      touch(view, MotionEvent.ACTION_DOWN, .46f, .52f - from);
      touch(view, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          .46f, .52f - from, .52f + from);
      touch(view, MotionEvent.ACTION_MOVE, .46f, .52f - to, .52f + to);
      touch(view, MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
          .46f, .52f - to, .52f + to);
    });
  }

  private void lift(ComicView view, float radius) {
    ui(() -> touch(view, MotionEvent.ACTION_UP, .46f, .52f - radius));
  }

  private int centerPixel(ComicView view) {
    Bitmap sample = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
    try {
      Canvas canvas = new Canvas(sample);
      canvas.translate(-view.getWidth() / 2f, -view.getHeight() / 2f);
      view.draw(canvas);
      return sample.getPixel(0, 0);
    } finally {
      sample.recycle();
    }
  }

  private void gestures() throws Exception {
    int previewWidth = app.comics.page(false).getWidth();
    RectF fit = new RectF(upper.viewport.bounds);
    pinch(upper, .10f, .25f);
    lift(upper, .25f);
    check("Pinching the larger screen zooms only that comic page",
        Math.abs(upper.viewport.zoom - 2.5f) < .03f && lower.viewport.zoom == 1);
    until(() -> app.comics.page(false).getWidth() > previewWidth, "higher-detail scan");
    check("Zoom loads original detail within the per-scan memory budget",
        app.comics.page(false).getWidth() == 1536
            && app.comics.page(false).getAllocationByteCount() <= 16_000_000);
    float focus = upper.getWidth() * .52f;
    check("The point beneath the pinch stays under the fingers",
        Math.abs((focus - fit.left) / fit.width()
            - (focus - upper.viewport.bounds.left) / upper.viewport.bounds.width()) < .005f);
    int[] pixels = new int[2];
    ui(() -> {
      pixels[0] = centerPixel(upper);
      touch(upper, MotionEvent.ACTION_DOWN, .2f, .15f);
      touch(upper, MotionEvent.ACTION_MOVE, .8f, .85f);
      touch(upper, MotionEvent.ACTION_UP, .8f, .85f);
      pixels[1] = centerPixel(upper);
    });
    check("Focused comic pages retain the original scan colors",
        !upper.getDefaultFocusHighlightEnabled() && !lower.getDefaultFocusHighlightEnabled()
            && pixels[0] == Color.WHITE);
    check("Dragging the magnified scan reveals a different panel on the larger screen",
        pixels[0] == Color.WHITE && pixels[1] != pixels[0]
            && upper.viewport.panX > 0 && upper.viewport.panY > 0);
    check("Panning keeps enlarged image edges against the viewport",
        upper.viewport.bounds.left <= 1 && upper.viewport.bounds.top <= 1
            && upper.viewport.bounds.right >= upper.getWidth() - 1);

    pinch(lower, .12f, .24f);
    lift(lower, .24f);
    ui(() -> {
      touch(lower, MotionEvent.ACTION_DOWN, .48f, .77f);
      touch(lower, MotionEvent.ACTION_MOVE, .42f, .26f);
      touch(lower, MotionEvent.ACTION_UP, .42f, .26f);
    });
    check("A drag on the zoomed smaller page pans without turning",
        lower.viewport.zoom > 1.9f && lower.viewport.panX < 0 && app.comics.index() == 0);

    pinch(lower, .30f, .09f);
    float held = lower.viewport.zoom;
    check("The page follows an inward pinch below fit size", held > .5f && held < .75f);
    lift(lower, .09f);
    until(() -> lower.viewport.zoom > held + .01f && lower.viewport.zoom < .999f, "animated return frame");
    until(() -> lower.viewport.zoom == 1, "return to fit");
    check("Release animates back to a centered whole page",
        lower.viewport.panX == 0 && lower.viewport.panY == 0 && upper.viewport.zoom > 2);
    ui(() -> {
      touch(lower, MotionEvent.ACTION_DOWN, .46f, .80f);
      touch(lower, MotionEvent.ACTION_MOVE, .46f, .30f);
      touch(lower, MotionEvent.ACTION_UP, .46f, .20f);
    });
    until(() -> app.comics.index() == 1 && app.comics.page(true) != null, "swipe after fitting");
    check("A fitted swipe turns one page and resets both viewports",
        upper.viewport.zoom == 1 && lower.viewport.zoom == 1);
  }

  void exercise() throws Exception {
    File file = fixture();
    String uri = Uri.fromFile(file).toString();
    boolean stacked = app.stackedReading;
    int rotation = app.rotation;
    try {
      ui(() -> {
        app.setStackedReading(true);
        app.rotation = 90;
        app.appearance();
        app.prefs.edit().putInt(app.key(uri) + "comicPage", 0).commit();
        app.open(new Library.Entry(uri, file.getName(), false));
      });
      until(() -> app.mode.equals("comic") && !app.busy && app.comics.page(false) != null
          && app.comics.page(true) != null, "comic viewports");
      ui(() -> {
        upper = (ComicView) app.comics.primary(app.top);
        lower = (ComicView) app.controls.root.getChildAt(0);
      });
      until(() -> !upper.viewport.bounds.isEmpty() && !lower.viewport.bounds.isEmpty(), "drawn scans");
      gestures();
      for (int angle : new int[] {0, 180, 270}) {
        ui(() -> {
          app.rotation = angle;
          app.appearance();
        });
        until(() -> app.controls.root.getRotation() == angle && app.top.pageHost.getRotation() == angle,
            "comic rotation " + angle);
        pinch(upper, .10f, .20f);
        lift(upper, .20f);
        check("Larger-screen pinch follows the " + angle + " degree rotation", upper.viewport.zoom > 1.8f);
        ui(upper::resetViewport);
      }
    } finally {
      ui(() -> {
        app.library();
        app.rotation = rotation;
        app.stackedReading = stacked;
        app.appearance();
      });
    }
  }
}
