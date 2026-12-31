# Changelog

## [Unreleased]

## [0.9.0] — 2026-12-30

### Added

- **Browse by cover.** Tap the grid icon beside **Sort** to switch between
  the list and a shelf of covers. With previews on, tap a cover to see it
  on the other screen and tap again to open the book.
- **Read on either screen.** Choose **Large only** or **Small only** in
  **Menu → Screen layout**. The other screen can show the book cover, stay
  black or run another Android app while you read and browse your library.
- **Navigate from the other screen.** Keep an EPUB open while browsing
  **Contents**, **Bookmarks** or **Highlights**. Jump straight to a chapter
  or heading, or revisit a highlight with its color and attached note.
  Comics have **Pages** and **Bookmarks**. Tap an entry to jump to it or
  choose **Menu → Browse other screen** to use the controller.
- **Bookmark comic pages.** Choose **Menu → Bookmark page** to save your
  place. Bookmarks travel with the comic’s `.duoreader` file.
- **Customize reading buttons.** Set separate shortcuts for books and
  comics in **Preferences → Reading buttons**. Reset either set independently.

### Changed

- Diagrams in **Screen layout** show rotation, page proportions and how far
  each turn advances. **One page** moves from pages 1–2 to 2–3. **Two pages**
  moves from 1–2 to 3–4.
- EPUB pages curl across the hinge and comic pages slide together. A brief
  reflection spreads from the spine when you open a book outside Night mode.
  Turn off **Preferences → Page animations** for instant turns.
- **A** turns the page by default and still confirms menu choices. **L2**
  focuses the reading controls, **R2** opens screen layout and **Start** opens
  the menu. The D-pad follows your grip in all four rotations.

### Fixed

- More EPUB covers appear in the library, previews and on the other screen.
  Duo Reader recognizes image paths, HTML and SVG cover pages, and portrait
  scans at the start of a book. Your book files stay unchanged.
- Pages stay in reading order in all four rotations, including when the
  smaller screen comes first. Changing layouts during a turn keeps your place.
- Holding **A** while opening a book no longer skips a page.
- Controller focus no longer tints comic artwork.

### Upgrading

Install over your current version to keep your library, progress, notes and
settings. Existing book shortcuts carry over. The D-pad now has fixed actions.
**Black screen** keeps the panel powered. The text editor uses both screens.

## [0.8.0] — 2026-12-20

### Added

- Take your progress, bookmarks, highlights and notes with you by copying each
  book's `.duoreader` file alongside it. Comics keep their page number and text
  files keep their cursor position. Each collection stores its icon in
  `folder.duoreader`.
- Long-press a library item or choose **Menu → Manage selected item** to rename,
  move or delete it, or to change a collection's icon. Renaming a book keeps
  its file extension and reading data.
- With EPUB controls hidden, tap the first page's top-left corner or the second
  page's top-right corner to bookmark that page.

### Changed

- The library reloads when you return and watches the open folder for changes.
  It also checks every ten seconds in case the folder provider skips a notification.
- Search, notes and the editor use a staggered QWERTY keyboard with a wide space
  bar, one-shot Shift and a symbols layout.
- Reader menus group related controls and mark the **Library** exit in red.
  **Match page sizes** and **Use full screen** describe what tapping will do.
  **Resume** and **Sort** have new icons, and the library preview has more room.
- Night mode uses a pure black background for OLED screens.

### Fixed

- Moving the left stick while reading no longer changes the text size. The D-pad
  size controls still work.
- EPUBs and comics show 100% when the last page appears on either screen.

### Upgrading

Install over your current version to keep your settings and library. Duo Reader
automatically saves existing reading data beside books in writable folders.
Anyone with access to those plain-text files can read your notes and quotations.
If a folder is read-only, changes stay on the device. Unsaved drafts and app
settings also stay on the device.

## [0.7.2] — 2026-12-17

### Fixed

- The larger screen now shows pure black borders around EPUB and comic pages
  when **Match screens** is on. This works in all four orientations.

## [0.7.1] — 2026-12-15

### Added

- Stacked page turns for EPUBs and comics advance one screen at a time. Choose
  the mode from either reader menu or Preferences.
- Pinch to zoom and drag to pan comic pages on either display. Releasing a page
  below its fitted size animates it back to the center.
- 49 new collection icons and redrawn artwork for the 32 existing choices.
  The picker groups all 81 by theme and uses Folder for retired icons.
- Sort the library by file name, last opened, last modified or file type. The
  selected document and sort preference are retained when browsing collections.

### Changed

- The smaller display has a single library toolbar and compact book rows. The
  larger display shows the folder path, item count, sort order and controller guide.

### Fixed

- Enable EPUB passage selection on the larger screen, with highlights and notes
  anchored to that page and selection controls kept within its rotated viewport.

## [0.7.0] — 2026-11-25

### Added

- CBZ/CBR comics: two-page spreads, natural page order, covers, page picker,
  saved progress and bounded decoding for large scans.
- TXT/Markdown creation and editing: numbered/wrapped source, offline Markdown
  preview, compact themed keyboard, D-pad cursor movement and undo/redo.
- Text selection on the larger screen with Copy/Paste/Select all, plain-text
  paste, Unicode handling and normalized Windows line endings.
- Recoverable text drafts, restored cursor positions, encoding preservation
  and protection against overwriting externally modified files.
- Library management: create/delete collections and documents, move files or
  collections, and import supported files into the current collection.
- Automatic physical font-size matching, with optional independent EPUB sizes
  behind **Allow different font sizes**.
- Four saved reading orientations and quick left/justified/right EPUB alignment.

### Changed

- **Library** is in the top reading quick menu.
- Reading menus and the shared keyboard follow the library theme.
- Notes have visible passage badges, clearer icons and a larger, numbered,
  vertically scrolling multiline editor.
- EPUB curls lift from the edge/corner, widen as they turn, and reflect the
  correct source text. Held page edges track the finger.
- Updated feature documentation and added a second, update-focused poster.

### Fixed

- Separate font controls continue to work at the shared size limit.
- Editor keyboard height and cursor/keyboard focus in all four orientations.
- Reversed text selections replace/delete correctly and participate in undo.
- Atomic text saves and draft recovery preserve originals and user backup files.
- Library moves finish safely if the app closes; imports verify copied data,
  avoid overwriting existing files and clean up interrupted copies on the next launch.
- Library controls fit sideways orientations.
- Rotation buttons display their direction icons correctly.

### Compatibility

- Maintainer-tested on Retroid Pocket Duo. The earlier EPUB release was reported
  to work on AYN Thor; the maintainer has not tested that device.
- Comic tests use generated CBZ and RAR 4/5 archives, corrupt-image fixtures
  and a 192-megapixel scan. Full real-world manga volumes need broader testing.
- Install over the previous version to keep app data. Re-select the library
  folder if write permission is needed. See the README for format limits.
- The next focus is polish, more testing and bug fixes.

## [0.6.1] — 2026-11-24

- First public release: offline dual-screen EPUB reading, library themes,
  matched page areas, page curls, search, bookmarks, highlights, notes,
  English dictionary and configurable button controls.

[Unreleased]: https://github.com/mollahsabbir/duoreader/compare/v0.9.0...develop
[0.9.0]: https://github.com/mollahsabbir/duoreader/releases/tag/v0.9.0
[0.8.0]: https://github.com/mollahsabbir/duoreader/releases/tag/v0.8.0
[0.7.2]: https://github.com/mollahsabbir/duoreader/releases/tag/v0.7.2
[0.7.1]: https://github.com/mollahsabbir/duoreader/releases/tag/v0.7.1
[0.7.0]: https://github.com/mollahsabbir/duoreader/releases/tag/v0.7.0
[0.6.1]: https://github.com/mollahsabbir/duoreader/releases/tag/v0.6.1
