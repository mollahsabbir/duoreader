package io.duoreader;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Xml;
import java.io.ByteArrayInputStream;
import java.util.*;
import java.util.regex.Pattern;
import org.w3c.dom.*;
import org.xmlpull.v1.XmlPullParser;

/** Collect local references while parsing the package. Read art only on a cover request. */
final class EpubCover {
  private static final int MAX_SOURCES = 6;
  private static final int MAX_PAGE_BYTES = 128 * 1024;
  private static final Pattern PAGE = Pattern.compile("(?i)\\.(x?html?|svg|xml)$");
  private static final Pattern COVER_NAME =
      Pattern.compile("(?i)^(front[-_ ]?)?cover([-_ ]?(image|page|art))?\\.(png|jpe?g|gif|webp|svg|x?html?)$");
  private static final Pattern NOTICE = Pattern.compile("(?i)(^|/)(notice|copyright|nav|toc)\\.x?html?$");
  private final Set<String> sources = new LinkedHashSet<>();
  private String namedImage = "", namedPage = "", landmark = "", opening = "";

  private static boolean local(String href) {
    return !href.isEmpty() && href.length() <= 4096 && !href.startsWith("#")
        && !href.startsWith("//") && href.indexOf(':') < 0;
  }

  private static String link(String base, String href) {
    href = href.trim();
    return local(href) ? Epub.resolve(href.startsWith("/") ? "" : base, href) : "";
  }

  private void add(String path) {
    if (sources.size() < MAX_SOURCES && local(path)) sources.add(path);
  }

  void manifestItem(Element item, String path, boolean featured) {
    if (!local(item.getAttribute("href"))) return;
    if (featured) add(path);
    String id = item.getAttribute("id");
    if (!id.equalsIgnoreCase("cover") && !id.equalsIgnoreCase("cover-image")
        && !COVER_NAME.matcher(path.substring(path.lastIndexOf('/') + 1)).matches()) return;
    if (item.getAttribute("media-type").startsWith("image/")) namedImage = path;
    else if (PAGE.matcher(path).find()) namedPage = path;
  }

  void metadata(String opf, Document doc, Map<String, Element> manifest) {
    NodeList metas = doc.getElementsByTagNameNS("*", "meta");
    for (int i = 0; i < metas.getLength() && sources.size() < MAX_SOURCES; i++) {
      Element meta = (Element) metas.item(i);
      if (!meta.getAttribute("name").trim().equalsIgnoreCase("cover")) continue;
      // EPUB 2 specifies an item ID. Some exporters write the relative filename instead.
      String value = meta.getAttribute("content").trim();
      if (value.isEmpty()) continue;
      Element item = manifest.get(value.startsWith("#") ? value.substring(1) : value);
      add(link(opf, item == null ? value : item.getAttribute("href")));
    }
    NodeList refs = doc.getElementsByTagNameNS("*", "reference");
    for (int i = 0; i < refs.getLength() && sources.size() < MAX_SOURCES; i++) {
      Element ref = (Element) refs.item(i);
      String type = ref.getAttribute("type").trim();
      if (type.equalsIgnoreCase("cover") || type.equalsIgnoreCase("other.ms-coverimage-standard"))
        add(link(opf, ref.getAttribute("href")));
    }
  }

  void navigation(String path, Document doc) {
    NodeList links = doc.getElementsByTagNameNS("*", "a");
    for (int i = 0; i < links.getLength(); i++) {
      Element a = (Element) links.item(i);
      String type = a.getAttributeNS("http://www.idpf.org/2007/ops", "type");
      if (Arrays.asList(type.split("\\s+")).contains("cover")) {
        landmark = link(path, a.getAttribute("href"));
        if (!landmark.isEmpty()) return;
      }
    }
  }

  void openingPage(String path) {
    if (opening.isEmpty() && local(path) && !NOTICE.matcher(path).find()) opening = path;
  }

  Bitmap load(Epub book, int max) {
    if (max <= 0) return null;
    Set<String> tried = new HashSet<>();
    Set<String> candidates = new LinkedHashSet<>(sources);
    for (String path : new String[]{landmark, namedImage, namedPage})
      if (candidates.size() < MAX_SOURCES && local(path)) candidates.add(path);
    for (String path : candidates) {
      if (Thread.currentThread().isInterrupted()) return null;
      Bitmap bitmap = read(book, path, max, false, tried);
      if (bitmap != null) return bitmap;
    }
    if (opening.isEmpty() || candidates.contains(opening) || Thread.currentThread().isInterrupted())
      return null;
    return read(book, opening, max, true, tried);
  }

  private static Bitmap read(Epub book, String path, int max, boolean guess, Set<String> tried) {
    if (!guess && !PAGE.matcher(path).find()) return image(book, path, max, false, tried);
    try {
      return pageImage(book, path, max, guess, tried);
    } catch (Exception ignored) {
      // Missing, malformed or oversized cover pages must not prevent reading.
      return null;
    }
  }

  private static Bitmap image(Epub book, String path, int max, boolean guess, Set<String> tried) {
    try {
      if (!local(path) || tried.size() >= MAX_SOURCES || !tried.add(path)
          || Thread.currentThread().isInterrupted()) return null;
      byte[] data = book.bytes(path);
      if (guess) {
        // An undeclared first-page image might be a divider, publisher logo or tracking pixel.
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
        int w = bounds.outWidth, h = bounds.outHeight;
        if (w < 200 || h < 280 || h < w * 1.1f || h > w * 2.2f) return null;
      }
      return Epub.decode(data, max, max * 2);
    } catch (Exception ignored) {
      // Continue to the next reference if this one is missing or corrupt.
      return null;
    }
  }

  private static Bitmap pageImage(Epub book, String page, int max, boolean guess, Set<String> tried)
      throws Exception {
    XmlPullParser xml = Xml.newPullParser();
    xml.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false);
    xml.setInput(new ByteArrayInputStream(book.bytes(page, MAX_PAGE_BYTES)), null);
    boolean content = false;
    int text = 0, images = 0;
    for (int event = xml.nextToken(); event != XmlPullParser.END_DOCUMENT; event = xml.nextToken()) {
      if (xml.getDepth() > 64 || Thread.currentThread().isInterrupted()) break;
      if (guess && content && (event == XmlPullParser.TEXT || event == XmlPullParser.CDSECT)) {
        text += xml.getText().trim().length();
        if (text > 128) break;
      }
      if (event != XmlPullParser.START_TAG) continue;
      String name = xml.getName();
      if ("body".equalsIgnoreCase(name) || "svg".equalsIgnoreCase(name)) content = true;
      if (!content) continue;
      String href;
      if ("img".equalsIgnoreCase(name)) {
        href = xml.getAttributeValue(null, "src");
      } else if ("image".equalsIgnoreCase(name)) {
        href = xml.getAttributeValue(null, "href");
        if (href == null) href = xml.getAttributeValue("http://www.w3.org/1999/xlink", "href");
      } else continue;
      if (href == null || !local(href.trim())) continue;
      // An ornamental mark may precede the actual artwork on a scanned title page.
      if (guess && ("presentation".equals(xml.getAttributeValue(null, "role"))
          || "true".equals(xml.getAttributeValue(null, "aria-hidden")))) continue;
      Bitmap bitmap = image(book, link(page, href), max, guess, tried);
      images++;
      if (bitmap != null || images == 3 || tried.size() >= MAX_SOURCES) return bitmap;
    }
    return null;
  }
}
