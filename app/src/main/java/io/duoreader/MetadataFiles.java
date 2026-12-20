package io.duoreader;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import org.json.JSONObject;

/** One directory snapshot. Never derive a provider document ID from its display name. */
final class MetadataFiles {
  static final String SUFFIX = ".duoreader", FOLDER = "folder" + SUFFIX;
  private static final int LIMIT = 1024 * 1024;
  private final Map<String, Uri> files = new HashMap<>();
  private final Set<String> ambiguous = new HashSet<>();
  private final Set<String> stems = new HashSet<>();
  private final ReaderApp app;
  private final String directory;
  final List<Library.Entry> entries;

  MetadataFiles(ReaderApp app, String directory) throws Exception {
    this.app = app;
    this.directory = directory;
    entries = Library.list(app, directory, null, LibrarySort.NAME, this);
    for (Library.Entry e : entries) {
      if (e.folder) continue;
      String stem = stem(e).toLowerCase(Locale.ROOT);
      if (!stems.add(stem)) ambiguous.add(stem);
    }
  }

  private static String stem(Library.Entry entry) {
    return entry.name.substring(0, entry.name.lastIndexOf('.'));
  }

  void add(String name, Uri uri) {
    String key = name.toLowerCase(Locale.ROOT);
    if (files.put(key, uri) != null) files.put(key, Uri.EMPTY);
  }

  String name(Library.Entry book) throws Exception {
    String base = stem(book), simple = base + SUFFIX, qualified = book.name + SUFFIX;
    if ("folder".equalsIgnoreCase(base) || files.containsKey(qualified.toLowerCase(Locale.ROOT)))
      return qualified;
    if (ambiguous.contains(base.toLowerCase(Locale.ROOT))) {
      JSONObject existing = read(simple, "book");
      if (existing == null || !book.name.equals(existing.optString("file"))) return qualified;
    }
    return simple;
  }

  private Uri lookup(String name) throws IOException {
    Uri file = files.get(name.toLowerCase(Locale.ROOT));
    if (Uri.EMPTY.equals(file)) throw new IOException("Duplicate metadata files");
    return file;
  }

  private byte[] bytes(Uri uri) throws IOException {
    try (InputStream in = TextDocument.input(app, uri.toString())) {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] block = new byte[8192];
      for (int count; (count = in.read(block)) != -1; ) {
        if (out.size() + count > LIMIT) throw new IOException("Metadata exceeds 1 MB");
        out.write(block, 0, count);
      }
      return out.toByteArray();
    }
  }

  JSONObject read(String name, String kind) throws Exception {
    Uri file = lookup(name);
    if (file == null) return null;
    byte[] raw = bytes(file);
    // Bound nesting before Android's recursive JSON parser sees an external document.
    boolean string = false, escape = false;
    int depth = 0;
    for (byte c : raw) {
      if (escape) escape = false;
      else if (string && c == 92) escape = true;
      else if (c == '"') string = !string;
      else if (!string && (c == '{' || c == '[')) {
        if (++depth > 8) throw new IOException("Invalid metadata nesting");
      } else if (!string && (c == '}' || c == ']')) depth--;
    }
    JSONObject object = new JSONObject(new String(raw, StandardCharsets.UTF_8));
    if (object.getInt("duoreader") != 1 || !kind.equals(object.getString("kind"))
        || object.getLong("updated") < 0)
      throw new IOException("Unrecognized metadata, left untouched");
    return object;
  }

  void write(String name, JSONObject value, JSONObject previous) throws Exception {
    if (name.contains("/") || name.contains("\\") || name.startsWith(".")
        || name.getBytes(StandardCharsets.UTF_8).length > 255)
      throw new IOException("Invalid metadata filename");
    byte[] data = (value.toString() + "\n").getBytes(StandardCharsets.UTF_8);
    if (data.length > LIMIT) throw new IOException("Metadata exceeds 1 MB");
    Uri parent = Uri.parse(directory);
    Uri file = lookup(name);
    if (file != null && (previous == null ||
        !read(name, value.getString("kind")).toString().equals(previous.toString())))
      throw new IOException("Metadata changed during save");
    if ("file".equals(parent.getScheme())) {
      File folder = new File(parent.getPath());
      File target = file == null ? new File(folder, name) : new File(file.getPath());
      if (Files.isSymbolicLink(target.toPath()) || file == null && target.exists())
        throw new IOException("Metadata name is already in use");
      File temp = File.createTempFile(".duoreader-", ".tmp", folder);
      try {
        try (FileOutputStream output = new FileOutputStream(temp)) {
          output.write(data);
          output.getFD().sync();
        }
        if (file == null) Files.move(temp.toPath(), target.toPath());
        else Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING);
      } finally {
        temp.delete();
      }
      files.put(name.toLowerCase(Locale.ROOT), Uri.fromFile(target));
      return;
    }
    ContentResolver resolver = app.getContentResolver();
    LibraryStorage storage = new LibraryStorage(app, directory);
    if (file == null) {
      storage.require(directory, Document.FLAG_DIR_SUPPORTS_CREATE, "creating metadata");
      file = DocumentsContract.createDocument(
          resolver, storage.document(directory), "application/octet-stream", name);
      if (file == null) throw new IOException("Cannot create metadata");
      try {
        try (Cursor c = resolver.query(file, new String[] {Document.COLUMN_DISPLAY_NAME},
            null, null, null)) {
          if (c == null || !c.moveToFirst() || !name.equals(c.getString(0)))
            throw new IOException("Provider changed the metadata filename");
        }
        put(file, data);
        files.put(name.toLowerCase(Locale.ROOT), file);
      } catch (Exception failure) {
        DocumentsContract.deleteDocument(resolver, file);
        throw failure;
      }
    } else {
      storage.require(file.toString(), Document.FLAG_SUPPORTS_WRITE, "updating metadata");
      byte[] backup = bytes(file);
      try {
        put(file, data);
      } catch (Exception failure) {
        try {
          if (!Arrays.equals(bytes(file), backup)) put(file, backup);
        } catch (Exception restore) {
          failure.addSuppressed(restore);
        }
        throw failure;
      }
    }
  }

  private void put(Uri file, byte[] data) throws IOException {
    try (OutputStream out = app.getContentResolver().openOutputStream(file, "rwt")) {
      if (out == null) throw new IOException("Cannot write metadata");
      out.write(data);
    }
    if (!Arrays.equals(bytes(file), data)) throw new IOException("Metadata verification failed");
  }

  void remove(String name, JSONObject expected) throws Exception {
    Uri file = lookup(name);
    if (expected == null || file == null || !expected.toString().equals(read(name, "book").toString()))
      return;
    if ("file".equals(file.getScheme())) Files.delete(new File(file.getPath()).toPath());
    else {
      new LibraryStorage(app, directory).require(
          file.toString(), Document.FLAG_SUPPORTS_DELETE, "removing metadata");
      if (!DocumentsContract.deleteDocument(app.getContentResolver(), file))
        throw new IOException("Previous metadata could not be removed");
    }
  }
}
