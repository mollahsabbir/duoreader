package io.duoreader;

import android.content.*;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.*;

public final class ControlsActivity extends ReaderActivity {
  public ReaderUi ui;
  private PortraitHost orientationHost;
  final Runnable restorePrimary =
      () -> {
        if (!app.pairedTasks.canRestorePanels() || app.releases(false)
            || isFinishing()
            || app.top != null && app.top.isForeground()) return;
        Intent intent =
            new Intent(this, MainActivity.class)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        startActivity(
            intent,
            android.app.ActivityOptions.makeBasic()
                .setLaunchDisplayId(Display.DEFAULT_DISPLAY)
                .toBundle());
      };
  private final Runnable refresh =
      () -> {
        if (ui != null) {
          if (!app.controlsOnLarge()) app.controls = ui;
          ui.refresh();
        }
      };

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    app.bottom = this;
    windowSettings();
    ui = new ReaderUi(this, app);
    if (!app.controlsOnLarge()) app.controls = ui;
    orientationHost = new PortraitHost(this, ui.root);
    setContentView(orientationHost);
    app.listeners.add(refresh);
    ui.refresh();
  }

  @Override
  public void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    app.pairedTasks.launchRequested();
    windowSettings();
    getWindow().getDecorView().removeCallbacks(restorePrimary);
    getWindow().getDecorView().postDelayed(restorePrimary, 240);
  }

  public void windowSettings() {
    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
    if (orientationHost != null) orientationHost.updateGrip();
    getWindow()
        .getDecorView()
        .setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    if (app.awake) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    WindowManager.LayoutParams p = getWindow().getAttributes();
    p.screenBrightness = app.brightness;
    getWindow().setAttributes(p);
  }

  @Override
  public boolean dispatchKeyEvent(KeyEvent event) {
    event = ReaderInput.orient(event, app.rotation);
    if (app.controls != null && app.controls.handleKey(event)) return true;
    if (app.controlsOnLarge() && app.top != null)
      return app.top.getWindow().superDispatchKeyEvent(event);
    return super.dispatchKeyEvent(event);
  }

  @Override
  public boolean dispatchGenericMotionEvent(MotionEvent event) {
    if (app.controller.motion(event)) return true;
    return super.dispatchGenericMotionEvent(event);
  }

  @Override
  public void onBackPressed() {
    if (app.controls != null) app.controls.back();
  }

  @Override
  public void onPause() {
    app.pairedTasks.paused(this);
    if (ui != null) ui.hideFeedback();
    getWindow().getDecorView().removeCallbacks(restorePrimary);
    app.controller.cancel();
    app.save();
    super.onPause();
  }

  @Override
  public void onResume() {
    super.onResume();
    app.pairedTasks.resumed(this);
    windowSettings();
    getWindow().getDecorView().postDelayed(restorePrimary, 240);
  }

  @Override
  public void onConfigurationChanged(Configuration config) {
    super.onConfigurationChanged(config);
    ui.rebuild();
    windowSettings();
  }


  @Override
  public void onDestroy() {
    app.pairedTasks.destroyed(this);
    app.listeners.remove(refresh);
    if (ui != null) ui.destroy();
    if (app.bottom == this) app.bottom = null;
    if (app.controls == ui) app.controls = null;
    super.onDestroy();
  }


  @Override
  public void onUserLeaveHint() {
    super.onUserLeaveHint();
    app.pairedTasks.userLeaving(this);
  }

  @Override
  public void onStop() {
    super.onStop();
    app.pairedTasks.stopped(this);
  }
}
