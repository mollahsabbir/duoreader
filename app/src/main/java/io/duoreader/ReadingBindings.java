package io.duoreader;

import android.content.SharedPreferences;
import android.view.KeyEvent;

/** Reading shortcuts only. Dialog and library navigation always keep their usual keys. */
public final class ReadingBindings {
  public enum Action {
    PREVIOUS("previous", "Turn backward", true),
    NEXT("next", "Turn forward", true),
    FONT_UP("font_up", "Font size +", true),
    FONT_DOWN("font_down", "Font size −", true),
    COLORS("colors", "Cycle page colors", false),
    FONT("font", "Cycle typeface", false),
    CONTROLS("controls", "Show reading controls", false),
    MENU("menu", "Reading menu", false),
    BOOKMARK("bookmark", "Bookmark small or only page", false),
    FIRST_BOOKMARK("first_bookmark", "Bookmark large or only page", false),
    CONTENTS("contents", "Contents", false),
    SEARCH("search", "Search book", false),
    NOTES("notes", "Bookmarks & notes", false),
    DICTIONARY("dictionary", "English dictionary", false),
    SELECT_PASSAGE("select_passage", "Select a passage", false),
    MATCH("match", "Toggle same page shape", false),
    LAYOUT("layout", "Screen layout", false),
    PAGES("pages", "Go to comic page", false),
    FIT("fit", "Reset comic zoom", false),
    LIBRARY("library", "Return to library", false),
    BACK("back", "Back / close controls", false),
    NONE("none", "Do nothing", false);
    public final String id, label;
    public final boolean repeatable;

    Action(String id, String label, boolean repeatable) {
      this.id = id;
      this.label = label;
      this.repeatable = repeatable;
    }
  }

  public static final int[] KEYS = {
    KeyEvent.KEYCODE_BUTTON_A,
    KeyEvent.KEYCODE_BUTTON_B,
    KeyEvent.KEYCODE_BUTTON_X,
    KeyEvent.KEYCODE_BUTTON_Y,
    KeyEvent.KEYCODE_BUTTON_L1,
    KeyEvent.KEYCODE_BUTTON_R1,
    KeyEvent.KEYCODE_BUTTON_L2,
    KeyEvent.KEYCODE_BUTTON_R2,
    KeyEvent.KEYCODE_BUTTON_SELECT
  };
  public static final String[] LABELS = {
    "A", "B", "X", "Y", "L1", "R1", "L2", "R2", "Select"
  };
  private static final Action[] DEFAULTS = {
    Action.NEXT,
    Action.BACK,
    Action.MENU,
    Action.BOOKMARK,
    Action.PREVIOUS,
    Action.NEXT,
    Action.CONTROLS,
    Action.LAYOUT,
    Action.LIBRARY
  };
  private final SharedPreferences prefs;
  final boolean comic;
  private final String prefix;

  public ReadingBindings(SharedPreferences prefs) {
    this(prefs, false);
  }

  ReadingBindings(SharedPreferences prefs, boolean comic) {
    this.prefs = prefs;
    this.comic = comic;
    prefix = comic ? "comicBinding." : "binding.";
  }

  boolean supports(Action action) {
    switch (action) {
      case PAGES:
      case FIT:
        return comic;
      case NEXT:
      case PREVIOUS:
      case CONTROLS:
      case MENU:
      case COLORS:
      case MATCH:
      case LAYOUT:
      case LIBRARY:
      case BACK:
      case NONE:
        return true;
      default:
        return !comic;
    }
  }

  private static int index(int key) {
    for (int i = 0; i < KEYS.length; i++) if (KEYS[i] == key) return i;
    return -1;
  }

  public boolean contains(int key) {
    return index(key) >= 0;
  }

  public Action get(int key) {
    int i = index(key);
    if (i < 0) return Action.NONE;
    Action fallback = DEFAULTS[i];
    if (comic && key == KeyEvent.KEYCODE_BUTTON_Y) fallback = Action.PAGES;
    String id = prefs.getString(prefix + key, fallback.id);
    for (Action action : Action.values()) if (action.id.equals(id) && supports(action)) return action;
    return fallback;
  }

  public boolean set(int key, Action action) {
    if (!contains(key) || action == null || !supports(action)) return false;
    prefs.edit().putString(prefix + key, action.id).apply();
    return true;
  }

  public boolean reset() {
    SharedPreferences.Editor edit = prefs.edit();
    for (int key : KEYS) edit.remove(prefix + key);
    edit.apply();
    return true;
  }
}
