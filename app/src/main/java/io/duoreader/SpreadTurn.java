package io.duoreader;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.animation.LinearInterpolator;

/** One clock for both pages. A held drag previews a turn without changing the saved place. */
public final class SpreadTurn {
  private final ReaderApp app;
  public boolean active, interactive;
  public float progress, upperProgress = 1, lowerProgress = 1;
  public int direction, queued;
  public float originY = .5f, tilt;
  public long lastSettleDuration;
  private ReaderApp.Location target;
  private PaperView upper, lower;
  private ValueAnimator animator;

  SpreadTurn(ReaderApp app) {
    this.app = app;
  }

  private boolean prepare(int dir, boolean finger) {
    if (active || app.book == null || app.busy || !app.mode.equals("reading")) return false;
    target = app.turnTarget(dir);
    if (target == null) return false;
    try {
      boolean small = app.screens == ReadingScreens.SMALL;
      ReaderApp.Page first = app.paginator.screenPage(target, small);
      ReaderApp.Page second =
          app.screens.single() || app.end(first.next)
              ? null
              : app.paginator.screenPage(first.next, true);
      upper = small || app.top == null ? null : app.top.paper;
      lower = !app.screens.showsPage(true) || app.controls == null ? null : app.controls.paper;
      direction = dir;
      active = true;
      interactive = finger;
      int percent = ReaderApp.spreadPercent(first, second);
      originY = finger ? .5f : .92f;
      tilt = 0;
      if (upper != null) upper.prepareTurn(first, percent, app.bookmarkedAt(first.start), dir);
      if (lower != null) {
        ReaderApp.Page page = small ? first : second;
        lower.prepareTurn(page, percent, page != null && app.bookmarkedAt(page.start), dir);
      }
      frame(0);
      if (app.controls != null) app.controls.hideControls();
      return true;
    } catch (Exception e) {
      cancel();
      app.status = "Cannot turn this page: " + e.getMessage();
      return false;
    }
  }

  public void start(int dir) {
    if (prepare(dir, false)) settle(1, true, app.stacked() || app.screens.single() ? 240 : 400);
  }

  public boolean beginDrag(int dir) {
    return prepare(dir, true);
  }

  public void drag(float amount) {
    if (!active || !interactive) return;
    if (app.stacked()) {
      frame(amount);
      return;
    }
    // The crease travels half as far as the held edge; that edge moves with the finger.
    frame(Math.max(0, Math.min(.5f, amount * .25f)));
  }

  public void drag(float amount, float origin, float angle) {
    originY = Math.max(0, Math.min(1, origin));
    tilt = Math.max(-.16f, Math.min(.16f, angle));
    drag(amount);
  }

  public void release(boolean commit) {
    release(commit, 0);
  }

  public void release(boolean commit, float pixelsPerSecond) {
    if (active && interactive) {
      interactive = false;
      float extent = lower != null ? lower.dragExtent() : upper != null ? upper.dragExtent() : 960;
      float speed = Math.min(4, Math.abs(pixelsPerSecond) / extent);
      long total = app.stacked() ? 280 : Math.round(760 - 540 * Math.min(1, speed / 3));
      settle(commit ? 1 : 0, commit, total);
    }
  }

  private void frame(float value) {
    progress = Math.max(0, Math.min(1, value));
    float first = Math.max(0, Math.min(1, progress * 2)),
        second = Math.max(0, Math.min(1, progress * 2 - 1));
    boolean together = app.stacked() || app.screens.single();
    upperProgress = together ? progress : (direction > 0 ? second : first);
    lowerProgress = together ? progress : (direction > 0 ? first : second);
    if (upper != null) upper.turnFrame(upperProgress, originY, tilt);
    if (lower != null) lower.turnFrame(lowerProgress, originY, tilt);
  }

  private void settle(float end, boolean commit, long total) {
    lastSettleDuration = Math.max(90, Math.round(total * Math.abs(end - progress)));
    animator = ValueAnimator.ofFloat(progress, end);
    animator.setDuration(lastSettleDuration);
    animator.setInterpolator(new LinearInterpolator());
    animator.addUpdateListener(a -> frame((float) a.getAnimatedValue()));
    animator.addListener(
        new AnimatorListenerAdapter() {
          @Override
          public void onAnimationEnd(Animator a) {
            complete(commit);
          }
        });
    animator.start();
  }

  private void complete(boolean commit) {
    int pending = queued;
    queued = 0;
    ReaderApp.Location next = target;
    int dir = direction;
    stopAnimator();
    active = false;
    interactive = false;
    if (upper != null) upper.finishTurn();
    if (lower != null) lower.finishTurn();
    upper = null;
    lower = null;
    if (commit) app.commitTurn(dir, next);
    if (pending != 0) app.main.post(() -> app.turn(pending));
  }

  private void stopAnimator() {
    if (animator != null) {
      animator.removeAllListeners();
      animator.removeAllUpdateListeners();
      animator.cancel();
      animator = null;
    }
  }

  public void cancel() {
    queued = 0;
    if (active) complete(false);
    else stopAnimator();
  }
}
