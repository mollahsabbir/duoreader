package io.duoreader;

/** Physical page placement. The saved reading anchor always refers to the first visible page. */
enum ReadingScreens {
  BOTH("Both screens"), LARGE("Large only"), SMALL("Small only");

  enum Other {
    BLACK("Black screen"), COVER("Book cover"), APPS("Other app"),
    CONTENTS("Contents"), BOOKMARKS("Bookmarks"), HIGHLIGHTS("Highlights");

    final String label;

    Other(String label) {
      this.label = label;
    }

    static Other stored(String id) {
      if ("PASSAGE".equals(id)) return CONTENTS;
      for (Other value : values()) if (value.name().equals(id)) return value;
      return BLACK;
    }

    boolean index() {
      return this == CONTENTS || this == BOOKMARKS || this == HIGHLIGHTS;
    }

    Other forDocument(boolean comic) {
      return comic && this == HIGHLIGHTS ? CONTENTS : this;
    }

    String title(boolean comic) {
      return comic && this == CONTENTS ? "Pages" : label;
    }
  }

  final String label;

  ReadingScreens(String label) {
    this.label = label;
  }

  static ReadingScreens stored(String id) {
    for (ReadingScreens value : values()) if (value.name().equals(id)) return value;
    return BOTH;
  }

  boolean single() {
    return this != BOTH;
  }

  boolean showsPage(boolean lower) {
    return this == BOTH || lower == (this == SMALL);
  }

  // The physical small panel moves to the top at 180° and to the left at 270°.
  boolean smallFirst(int rotation) {
    return this == SMALL || this == BOTH && rotation >= 180;
  }

  boolean vertical(int rotation) {
    return this == BOTH && !ReadingOrientation.swapsAxes(rotation);
  }

  int step(boolean stacked) {
    return single() || stacked ? 1 : 2;
  }
}
