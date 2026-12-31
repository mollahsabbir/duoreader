package io.duoreader;

import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import io.duoreader.LayoutIcon.Kind;
import io.duoreader.ReadingScreens.Other;

/** Stage related choices together so a change cannot put the open settings on a released screen. */
final class ScreenLayoutPanel {
  private final ReaderUi ui;
  private final ReaderApp app;
  private final LinearLayout body, dual, single;
  private final TextView detail, turnHint, areaHint, rotationHint;
  private final java.util.ArrayList<Button> diagrams = new java.util.ArrayList<>();
  private final boolean comic, landscape;
  private ReadingScreens pages;
  private Other other;
  private boolean equal, stacked;
  private int rotation;

  ScreenLayoutPanel(ReaderUi ui) {
    this.ui = ui;
    app = ui.app;
    comic = app.mode.equals("comic");
    landscape = !ReadingOrientation.swapsAxes(app.rotation);
    pages = app.screens;
    other = app.otherScreen;
    equal = app.matchScreens;
    stacked = app.stackedReading;
    rotation = app.rotation;
    body = ui.column();
    dual = ui.column();
    single = ui.column();
    detail = hint();
    turnHint = hint();
    areaHint = hint();
    rotationHint = hint();
  }

  void show() {
    if (app.dualDisplay) {
      LinearLayout screens = section(body, "Read on");
      for (ReadingScreens choice : ReadingScreens.values())
        tile(screens, choice.label, Kind.valueOf(choice.name()), pages == choice, () -> pages = choice);

      body.addView(dual);
      LinearLayout turns = section(dual, "Pages per turn");
      tile(turns, "Two pages", Kind.SPREAD, !stacked, () -> stacked = false);
      tile(turns, "One page", Kind.STEP, stacked, () -> stacked = true);
      dual.addView(turnHint);
      LinearLayout areas = section(dual, "Page size");
      tile(areas, "Fill each screen", Kind.FULL, !equal, () -> equal = false);
      tile(areas, "Same page shape", Kind.EQUAL, equal, () -> equal = true);
      dual.addView(areaHint);

      body.addView(single);
      LinearLayout spare = section(single, "Other screen");
      LinearLayout navigation = ui.row();
      single.addView(navigation);
      for (Other choice : Other.values()) {
        if (choice != choice.forDocument(comic)) continue;
        tile(choice.index() ? navigation : spare, choice.title(comic), choice,
            choice == other.forDocument(comic), () -> other = choice);
      }
      single.addView(detail);
    }
    LinearLayout angles = section(body, "Rotation");
    for (int angle : new int[]{0, 90, 180, 270}) {
      Button b = ui.button(angle + "°", () -> {});
      b.setPadding(ui.dp(5), 0, ui.dp(5), 0);
      b.setContentDescription("Rotate " + angle + " degrees");
      ui.addWeighted(angles, b);
      b.setTag(angle);
      bind(angles, b, angle == rotation, () -> {
        rotation = angle;
        for (Button diagram : diagrams) style(diagram, diagram.isSelected());
      });
    }
    body.addView(rotationHint);
    refresh();
    ScrollView scroll = new ScrollView(ui.activity);
    scroll.addView(body);
    ui.showPanel("Screen layout", scroll, null, () -> {
      ui.dialog.dismiss();
      app.applyLayout(pages, other, equal, stacked, rotation);
    });
  }

  private TextView hint() {
    TextView text = ui.text("", 12, ui.muted());
    text.setPadding(ui.dp(5), ui.dp(landscape ? 1 : 3), ui.dp(5), ui.dp(landscape ? 1 : 4));
    return text;
  }

  private void refresh() {
    dual.setVisibility(pages.single() ? View.GONE : View.VISIBLE);
    single.setVisibility(pages.single() ? View.VISIBLE : View.GONE);
    boolean vertical = !ReadingOrientation.swapsAxes(rotation);
    turnHint.setText(stacked ? (vertical ? "Slide the bottom page up and bring in one new page."
        : "Slide the right page left and bring in one new page.")
        : (vertical ? "Turn the spread upward across the hinge."
            : "Turn both pages together, like an open book."));
    areaHint.setText(equal ? "Fit the large page to the small screen’s shape, with black borders."
        : "Use all available space on each display.");
    String spare = pages == ReadingScreens.SMALL ? "large" : "small";
    String active = pages == ReadingScreens.SMALL ? "small" : "large";
    switch (other.forDocument(comic)) {
      case BLACK:
        detail.setText("Keep the " + spare + " screen pure black. The panel stays powered.");
        break;
      case CONTENTS:
        detail.setText("Tap a " + (comic ? "page number" : "chapter") + " on the " + spare
            + " screen to jump there.");
        break;
      case BOOKMARKS:
        detail.setText("Jump to bookmarked pages from the " + spare + " screen.");
        break;
      case HIGHLIGHTS:
        detail.setText("Tap a highlight or note to find it in the book. Comics show page numbers.");
        break;
      case COVER:
        detail.setText("Show the book cover on the " + spare + " screen while you read.");
        break;
      case APPS:
        detail.setText("Read and browse on the " + active + " screen. Use another app on the "
            + spare + " screen.");
        break;
    }
    String grip = new String[]{"left", "bottom", "right", "top"}[rotation / 90];
    rotationHint.setText("Hold the device with the D-pad on the " + grip + ".");
  }

  static LinearLayout section(ReaderUi ui, LinearLayout parent, String name) {
    TextView heading = ui.text(name, 15, ui.ink());
    heading.setTypeface(Typeface.create("sans-serif-medium", 0));
    heading.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(2));
    parent.addView(heading);
    LinearLayout row = ui.row();
    parent.addView(row);
    return row;
  }

  private LinearLayout section(LinearLayout parent, String name) {
    return section(ui, parent, name);
  }

  private void tile(LinearLayout row, String title, Enum<?> icon, boolean selected, Runnable choose) {
    Button button = ui.button(title, () -> {});
    button.setTextSize(12);
    button.setGravity(Gravity.CENTER);
    int pad = ui.dp(landscape ? 6 : 1);
    button.setPadding(pad, ui.dp(4), pad, ui.dp(4));
    button.setCompoundDrawablePadding(ui.dp(2));
    LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, ui.dp(landscape ? 42 : 62), 1);
    size.setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
    row.addView(button, size);
    button.setTag(icon);
    diagrams.add(button);
    bind(row, button, selected, choose);
  }

  private void bind(LinearLayout row, Button button, boolean selected, Runnable choose) {
    style(button, selected);
    button.setOnClickListener(v -> {
      choose.run();
      if (button.getTag() instanceof Other) {
        for (Button option : diagrams)
          if (option.getTag() instanceof Other) style(option, option == v);
      } else {
        for (int i = 0; i < row.getChildCount(); i++)
          style((Button) row.getChildAt(i), row.getChildAt(i) == v);
      }
      refresh();
    });
  }

  private void style(Button button, boolean selected) {
    LibraryTheme theme = app.libraryTheme();
    int ink = selected ? theme.onAccent : theme.ink;
    int icon = selected ? theme.onAccent : theme.accent;
    button.setSelected(selected);
    button.setTextColor(ink);
    StateListDrawable background = new StateListDrawable();
    int fill = selected ? theme.accent : theme.surface;
    for (int state : new int[]{android.R.attr.state_pressed, android.R.attr.state_focused})
      background.addState(new int[]{state}, ui.shape(fill, theme.stick, 3));
    background.addState(new int[]{}, ui.shape(fill, selected ? theme.accent : theme.line, 1));
    button.setBackground(background);
    if (button.getTag() instanceof Integer)
      button.setCompoundDrawables(ReaderIcons.icon("rotate-" + button.getTag(),
          icon, ui.dp(22)), null, null, null);
    else {
      Object tag = button.getTag();
      Drawable image = tag instanceof Other && ((Other) tag).index()
          ? ReaderIcons.icon(ReaderIcons.action(button.getText().toString()), icon, ui.dp(landscape ? 21 : 25))
          : new LayoutIcon(Kind.valueOf(tag.toString()), rotation, icon, ui.dp(landscape ? 19 : 25));
      button.setCompoundDrawables(landscape ? image : null, landscape ? null : image, null, null);
    }
  }
}
