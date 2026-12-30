# Duo Reader

An offline EPUB/comic reader and TXT/Markdown editor for Retroid Pocket Duo.
Uses both displays through standard Android APIs, with no launcher dependency.

<img src="docs/update-0.7.0.png" width="540" alt="Duo Reader 0.7.0: comics, text and Markdown editing, four orientations, independent font sizes and library management">

[Download APK](https://github.com/mollahsabbir/duoreader/releases/latest) ·
[Changelog](CHANGELOG.md) · [Original reading poster](docs/poster.png)

## Features

**Reading**

- EPUB 2/3: two consecutive pages, with per-book progress and resume after restarts.
- CBZ/CBR: two-page comic spreads, natural filename order, page picker, covers,
  saved progress and downsampling for large scans.
- Stacked reading for EPUBs and comics. Each turn moves the lower page to the
  upper screen and brings one new page onto the lower screen.
- Independent pinch zoom and one-finger panning for comics on either display.
- EPUB fonts, text size, line spacing, margins, left/justified/right alignment,
  brightness and light, warm or OLED black night pages. Progress reaches 100%
  when the final page appears on either display.
- Physical font-size matching across displays by default; optional independent
  sizes for the larger and smaller screens.
- Synchronized EPUB page curls with corner lift, tilt, correct reflected text,
  finger tracking and speed-sensitive release.
- Contents, full-text search with highlighted matches, bookmarks, colored
  highlights on either screen and an offline English dictionary.
- Notes with visible passage badges, multiline editing, line numbers, soft wrap
  and vertical scrolling. Tap a note badge to read or edit it.

**Writing**

- Create and edit `.txt`, `.md` and `.markdown` files; preview Markdown offline.
- Source/preview on the larger screen with a staggered QWERTY keyboard on the
  smaller screen. Tap Shift for one capital or **#+=** for symbols. D-pad cursor
  movement follows wrapped lines.
- Larger-screen touch selection with Copy/Paste/Select all; plain-text paste,
  Unicode and normalized line endings.
- Undo/redo, explicit Save, recovered unsaved drafts and cursor restoration.
  Saves preserve text encoding/line endings and protect externally changed files.

**Library and controls**

- Tap **Sort** or press **R1** for file name in either direction, recently opened, recently
  modified or file type. Collections stay first. The choice applies throughout the library.
- The smaller display has a compact book list with **Resume**, **Sort**, **+**
  and **Menu**. The larger display shows the current folder, count, sort order
  and a preview of the selected item. Returning to the library reloads the folder.
  While browsing, Duo Reader watches for changes and also checks Android folder
  providers every ten seconds in case they skip notifications.
- A chosen Android folder and its collections, book covers, excerpts and 81
  theme-colored collection icons. Switch between **List** and **Covers** using
  the icon beside **Sort**. In Covers, tap a book to preview it on the large
  display, then tap the selected cover to open it. The D-pad moves through
  the grid, **A** opens and **B** goes back. The view is remembered.
- Select a collection and press **Y** to browse
  ten themes by swipe or **L1/R1**. A missing icon displays as Folder.
- Hold a library row or choose **Menu → Manage selected item** to rename, move
  or delete a book or collection, or change a collection icon. Renaming keeps
  the file extension. Deletion asks for confirmation.
- Import supported files from other locations into the current collection.
  Originals remain intact; duplicate filenames receive a number.
- Four persistent app orientations, with the D-pad at the bottom by default.
  Content and keyboard rotate internally while Android stays in landscape.
- Optional matching page areas, with borders on one pair of sides; transparent,
  auto-hiding reading controls that overlay the page without resizing it.
- Five library themes: GC, Ice Blue, Clear Purple, 16Bit and Black.
- Button navigation, configurable EPUB keybindings and smaller-screen touch
  controls. Both displays open, minimize and close together.
- Local reading positions and annotations; no account, sync, network permission
  or bundled books.

## Use

1. Download **Duo-Reader.apk** from [Releases](https://github.com/mollahsabbir/duoreader/releases/latest)
   under **Assets**. Install over the previous version to retain app data.
2. Open **Menu → Choose default books folder** and select your document folder.
   Subfolders become collections. Existing users may need to select the folder
   again to grant write access for editing and library management.
3. Open a document. In an EPUB, tap the smaller page for controls; long-press
   text on either screen to highlight, copy, annotate or define it. Bookmark the
   first page at its top left or the second at its top right with the controls
   hidden. The red **Library** button returns to browsing.

**Match page sizes** fits the larger page to the smaller display. Tap **Use full
screen** to undo this. Choose rotation in **Menu/Preferences**. Separate EPUB
font sizes require **Advanced display settings → Allow different font sizes**.
Choose **Menu → Page turns → Stacked** to advance one screen at a time. Swipe up
on the smaller screen to go forward or down to go back. The usual left/right
swipes and page-turn buttons also work. **Book spread** advances two screens.

Use **+** to create collections/TXT/Markdown files or **Import files** to copy up
to 64 supported files from Android's picker. Some providers support moving
individual files but not whole folders.

In the editor, **Save** writes the original; unsaved edits remain local drafts.
**Source / Preview** switches Markdown views. Long-press source text on the larger
screen for selection and clipboard actions. **Select** or **D-pad: Cursor/Keys**
switches between cursor movement and keyboard navigation; **A** selects a key.
**Y** inserts a space, **L1** deletes and **R1** inserts a newline.

| EPUB control | Default action |
| --- | --- |
| D-pad up / down | Font size up / down |
| D-pad left / right; L1 / R1 | Turn backward / forward |
| A / B | Show controls or confirm / back |
| X / Start | Menu |
| Y | Bookmark the smaller page |
| Select | Library |

Moving the left stick while reading leaves text size unchanged. In the library,
up/down selects, right/A opens and left/B goes to the parent.
Change EPUB shortcuts in **Menu → Keybindings**. Comics use left/right or
L1/R1 to turn pages; tap the smaller screen for page controls.
Pinch a comic page to zoom up to 4×, then drag to pan. Pinch below its fitted
size and release to ease the whole page back into view. At fitted size, swiping
the smaller screen turns the page.

## Taking your reading data with you

Duo Reader writes a small UTF-8 JSON file beside each supported document in your
writable library. For example, copy both `Story.epub` and `Story.duoreader` to
bring progress, last-opened time, bookmarks, highlights and notes to another
device. Comics save the page number and text documents save the cursor position.
Copy a collection's `folder.duoreader` along with its contents to bring its icon.
If two documents share a base name, Duo Reader can include the extension in the
metadata name, such as `Story.cbz.duoreader`. The name `folder.duoreader` is
reserved for the collection.

Anyone with access to those files can read the saved notes and quotations.
Prefer a shared Android folder you control if the library needs to survive
uninstalling the app. On the new device, choose the copied library folder.
Existing private reading data is exported automatically when the folder is
writable. The newer saved record wins when both copies have timestamps.
An unavailable or read-only folder leaves changes in private app storage.

## Compatibility and limits

Tested by the maintainer on Retroid Pocket Duo. A user reported the earlier EPUB
release working on AYN Thor; the maintainer has not tested that device. This is a pre-1.0
app; the next focus is polish, broader testing and bug fixes.

- EPUB: unencrypted, reflowable EPUB 2/3. No PDF, DRM, fixed layouts, full publisher
  CSS, embedded fonts or scripting. Font controls apply to EPUB, not image scans.
- Text: UTF-8 or BOM-marked UTF-16; up to 2 MB / 524,288 characters / 20,000 lines.
  Markdown preview is limited to 262,144 characters. Drafts save after a short pause.
- Comics: ZIP/RAR 4/5; PNG, JPEG, WebP, GIF and BMP images. Limits: 2 GB archive,
  10,000 entries, 64 MB per extracted image and 32 MB RAR dictionary. No encrypted
  or multipart archives. Damaged/unsupported scans show an error; GIFs are static.
- Unsaved drafts, app preferences and the private reading cache are removed by
  clearing app data or uninstalling. Metadata files are limited to 1 MB each.
  There is no built-in cloud sync.

## Build

Windows, PowerShell 7, JDK 17, Android SDK platform **35** and build-tools
**35.0.0**. Set `JAVA_HOME` and `ANDROID_SDK_ROOT`; no Gradle is required.
The build downloads checksum-pinned parser dependencies into `.local/dependencies`.

```powershell
.\build.ps1                 # Signed APK in dist/
.\tools\verify.ps1          # Compile app + instrumentation; no device access
```

`-Debug` builds a debuggable APK in `build/`. Device tests require an explicit
`-Run -Serial SERIAL`; use a test profile because they exercise saved settings.
Tests generate their own EPUB/text/comic fixtures. For force-stop recovery checks
after installing debug/test APKs, run `python tools/test-documents.py --serial SERIAL --adb PATH`.

Keep `.local/duoreader-debug.keystore` private and backed up. A different signing
key cannot update an existing installation. Outputs, local tools, keys and test
results are excluded from Git.

Source: `app/` · device tests: `tests/` · build/dictionary tools: `tools/`.

## LLM Usage Statement

OpenAI Codex was used extensively for code, UI design, refactoring, tests and
documentation, guided by the maintainer's requirements and feedback. AI image
tools were used for the app icon. Posters use actual screenshots composed
programmatically. The app has no LLM integration or AI service calls and runs offline.

## Licensing

Original code: [MIT](LICENSE). The dictionary, dependencies and third-party
poster imagery retain their own terms; see [notices](THIRD-PARTY-NOTICES.md).
No book files or embedded book fonts are distributed in the repository or APK.
