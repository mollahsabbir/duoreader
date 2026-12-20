package io.duoreader;

import android.text.InputFilter;
import android.view.*;
import android.widget.*;
import java.util.*;

/** One adaptive keypad for search, notes, and the document editor. */
public final class AppKeyboard extends LinearLayout {
  public interface Target {
    void insert(String text);

    void erase();
  }

  private final Target target;
  private final boolean multiline;
  private final int preferredHeight;
  private static final String[] QWERTY = {"1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnm"};
  private static final String[] SYMBOLS = {"!@#$%^&*()", "-_=+[]{}\\|", ";:'\"<>/?~", "\u0060€£¥…—•"};
  private final List<Button> characters = new ArrayList<>();
  private final Button shift, symbols;
  private boolean shifted, punctuation;

  public AppKeyboard(ReaderUi ui, Target target, boolean multiline) {
    super(ui.activity);
    this.target = target;
    this.multiline = multiline;
    preferredHeight = ui.dp(222);
    setOrientation(VERTICAL);
    shift = ui.button("Shift", () -> {
      shifted = !shifted;
      punctuation = false;
      updateKeys();
    });
    symbols = ui.button("#+=", () -> {
      punctuation = !punctuation;
      shifted = false;
      updateKeys();
    });
    for (int i = 0; i < QWERTY.length; i++) {
      LinearLayout row = ui.row();
      if (i == 2) inset(ui, row);
      if (i == 3) addKey(ui, row, shift, 1.5f);
      for (char ch : QWERTY[i].toCharArray()) {
        Button key = ui.button(String.valueOf(ch), () -> {});
        key.setOnClickListener(v -> {
          target.insert(key.getText().toString());
          if (shifted) {
            shifted = false;
            updateKeys();
          }
        });
        characters.add(key);
        addKey(ui, row, key, 1);
      }
      if (i == 2) inset(ui, row);
      if (i == 3) {
        Button delete = ui.button("⌫", target::erase);
        delete.setContentDescription("Backspace");
        addKey(ui, row, delete, 1.5f);
      }
      addView(row, new LayoutParams(-1, 0, 1));
    }
    LinearLayout actions = ui.row();
    addKey(ui, actions, symbols, 1.5f);
    addKey(ui, actions, ui.button(",", () -> target.insert(",")), 1);
    addKey(ui, actions, ui.button("Space", () -> target.insert(" ")), 4.5f);
    addKey(ui, actions, ui.button(".", () -> target.insert(".")), 1);
    if (multiline) addKey(ui, actions, ui.button("Enter", () -> target.insert("\n")), 2);
    else {
      addKey(ui, actions, ui.button("'", () -> target.insert("'")), 1);
      addKey(ui, actions, ui.button("?", () -> target.insert("?")), 1);
    }
    addView(actions, new LayoutParams(-1, 0, 1));
  }

  private void inset(ReaderUi ui, LinearLayout row) {
    row.addView(new Space(ui.activity), new LayoutParams(0, 0, .5f));
  }

  private void updateKeys() {
    shift.setSelected(shifted);
    symbols.setText(punctuation ? "ABC" : "#+=");
    int index = 0;
    for (int i = 0; i < QWERTY.length; i++) {
      String labels = punctuation ? SYMBOLS[i] : QWERTY[i];
      if (shifted) labels = i == 0 ? SYMBOLS[0] : QWERTY[i].toUpperCase(Locale.ROOT);
      for (int j = 0; j < labels.length(); j++)
        characters.get(index++).setText(labels.substring(j, j + 1));
    }
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int mode = MeasureSpec.getMode(heightSpec);
    if (mode != MeasureSpec.EXACTLY) {
      int height = preferredHeight;
      if (mode == MeasureSpec.AT_MOST) height = Math.min(height, MeasureSpec.getSize(heightSpec));
      heightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);
    }
    super.onMeasure(widthSpec, heightSpec);
  }

  private void addKey(ReaderUi ui, LinearLayout row, Button key, float weight) {
    key.setPadding(0, 0, 0, 0);
    key.setMinHeight(0);
    key.setMinimumHeight(0);
    key.setSingleLine(true);
    key.setTextSize(weight > 1 ? 12 : 15);
    LayoutParams params = new LayoutParams(0, -1, weight);
    params.setMargins(ui.dp(1), ui.dp(1), ui.dp(1), ui.dp(1));
    row.addView(key, params);
  }

  void focusFirstKey() {
    characters.get(0).requestFocusFromTouch();
  }

  public boolean handle(KeyEvent event) {
    int key = event.getKeyCode();
    boolean space = key == KeyEvent.KEYCODE_BUTTON_Y || key == KeyEvent.KEYCODE_SPACE;
    boolean erase = key == KeyEvent.KEYCODE_BUTTON_L1 || key == KeyEvent.KEYCODE_DEL;
    boolean enter =
        multiline && (key == KeyEvent.KEYCODE_BUTTON_R1 || key == KeyEvent.KEYCODE_ENTER);
    int unicode = event.getUnicodeChar();
    boolean character =
        unicode >= 32 && unicode != 127 && !event.isCtrlPressed() && !event.isAltPressed();
    if (!(space || erase || enter || character)) return false;
    if (event.getAction() == KeyEvent.ACTION_DOWN) {
      if (erase) target.erase();
      else if (space) target.insert(" ");
      else if (enter) target.insert("\n");
      else target.insert(new String(Character.toChars(unicode)));
    }
    return true;
  }

  public static AppKeyboard forText(
      ReaderUi ui, NumberedText field, boolean multiline, int maxLength) {
    field.setFilters(new InputFilter[] {new InputFilter.LengthFilter(maxLength)});
    return new AppKeyboard(
        ui,
        new Target() {
          public void insert(String text) {
            field.insert(text);
          }

          public void erase() {
            field.erase();
          }
        },
        multiline);
  }
}
