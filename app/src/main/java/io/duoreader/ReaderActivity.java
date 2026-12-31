package io.duoreader;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

/** Keep document picker results attached to the display that owns the library. */
public abstract class ReaderActivity extends Activity {
  public ReaderApp app;
  private static final int IMPORT_FILES = 42;
  private String importRoot, importParent;

  @Override
  public boolean dispatchTouchEvent(android.view.MotionEvent event) {
    if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN
        && app.controls != null && app.controls.activity == this) {
      app.cancelIndexJump();
      if (app.readingIndex != null) app.readingIndex.leave();
    }
    return super.dispatchTouchEvent(event);
  }

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    app = (ReaderApp) getApplication();
    if (state != null) {
      importRoot = state.getString("importRoot");
      importParent = state.getString("importParent");
      if (importParent != null) app.pairedTasks.beginExternalActivity(this);
    }
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request == 41 || request == IMPORT_FILES) app.pairedTasks.externalActivityReturned();
    if (request == IMPORT_FILES) {
      String root = importRoot, parent = importParent;
      importRoot = importParent = null;
      if (result == RESULT_OK && data != null && root != null && parent != null) {
        try {
          app.libraryManager.importFiles(root, parent, LibraryImporter.selected(data));
        } catch (Exception error) {
          message("Import", error.getMessage());
        }
      }
      return;
    }
    if (request == 41 && result == RESULT_OK && data != null) {
      Uri tree = data.getData();
      if (tree == null) return;
      try {
        getContentResolver()
            .takePersistableUriPermission(
                tree,
                data.getFlags()
                    & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
        app.setRoot(tree.toString());
        if (app.controls != null) app.controls.toast("Default library folder saved");
      } catch (Exception e) {
        message("Folder permission", e.getMessage());
      }
    }
  }

  private void message(String title, String details) {
    if (app.controls != null) app.controls.message(title, details);
  }

  @Override
  public void onSaveInstanceState(Bundle state) {
    state.putString("importRoot", importRoot);
    state.putString("importParent", importParent);
    super.onSaveInstanceState(state);
  }

  void importFiles() {
    ReaderUi ui = app.controls;
    if (ui == null || ui.activity != this) return;
    if (app.busy || app.loadingFolder || app.libraryManager.isWorking()) {
      ui.toast("Wait for the current operation");
      return;
    }
    if (ui.dialog != null) ui.dialog.dismiss();
    importRoot = app.root;
    importParent = app.folder;
    Intent picker =
        new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .setType("*/*")
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    try {
      app.pairedTasks.beginExternalActivity(this);
      startActivityForResult(picker, IMPORT_FILES);
    } catch (Exception error) {
      app.pairedTasks.externalActivityReturned();
      importRoot = importParent = null;
      ui.message("Import", "Android’s file picker could not open: " + error.getMessage());
    }
  }
}
