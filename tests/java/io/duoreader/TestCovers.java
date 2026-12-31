package io.duoreader;

import android.graphics.Bitmap;
import java.io.*;
import java.util.zip.*;

/** Generated EPUBs with different cover conventions and deliberately broken references. */
final class TestCovers {
  private static final String IMAGE = "<img src='../images/front%20art.jpg'/>";
  private static final String GUIDE = "<guide><reference type='cover' href='Text/jacket.htm#top'/></guide>";
  private static final String SVG =
      "<svg xmlns='http://www.w3.org/2000/svg' xmlns:xlink='http://www.w3.org/1999/xlink'>"
          + "<image xlink:href='../images/front%20art.jpg'/></svg>";

  private static void image(ZipOutputStream zip, String name, int w, int h, int color)
      throws IOException {
    Bitmap art = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
    try {
      art.eraseColor(color);
      zip.putNextEntry(new ZipEntry("OEBPS/images/" + name));
      if (!art.compress(Bitmap.CompressFormat.JPEG, 90, zip)) throw new IOException("JPEG failed");
      zip.closeEntry();
    } finally {
      art.recycle();
    }
  }

  private static String page(String body) {
    return "<html xmlns='http://www.w3.org/1999/xhtml'><body>" + body + "</body></html>";
  }

  private static void write(File file, String meta, String extra, String guide, String jacket,
      String opening) throws IOException {
    try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
      TestBooks.part(zip, "META-INF/container.xml",
          "<container><rootfiles><rootfile full-path='OEBPS/content.opf'/></rootfiles></container>");
      TestBooks.part(zip, "OEBPS/content.opf",
          "<package xmlns='http://www.idpf.org/2007/opf'><metadata><title>Beacon</title>"
              + "<meta name='cover' content='" + meta + "'/></metadata><manifest>"
              + "<item id='coverpng' href='images/front%20art.jpg' media-type='image/jpeg'/>"
              + "<item id='small' href='images/mark.jpg' media-type='image/jpeg'/>"
              + "<item id='first' href='Text/page_0.html' media-type='application/xhtml+xml'/>"
              + "<item id='second' href='Text/page_1.html' media-type='application/xhtml+xml'/>"
              + "<item id='legal' href='Text/notice.html' media-type='application/xhtml+xml'/>"
              + "<item id='jacket' href='Text/jacket.htm' media-type='application/xhtml+xml'/>"
              + extra + "</manifest><spine><itemref idref='jacket' linear='no'/>"
              + "<itemref idref='legal'/><itemref idref='first'/><itemref idref='second'/>"
              + "</spine>" + guide + "</package>");
      TestBooks.part(zip, "OEBPS/Text/notice.html", page("Publication notice"));
      TestBooks.part(zip, "OEBPS/Text/jacket.htm", page(jacket));
      TestBooks.part(zip, "OEBPS/Text/page_0.html", page(opening));
      TestBooks.part(zip, "OEBPS/Text/page_1.html", page(IMAGE));
      TestBooks.part(zip, "OEBPS/images/broken.jpg", "Invalid image");
      image(zip, "front art.jpg", 320, 480, 0xff167ecb);
      image(zip, "mark.jpg", 212, 188, 0xffcb4316);
    }
  }

  private static void expect(FeatureTest test, File file, String label, boolean expected)
      throws Exception {
    try (Epub book = new Epub(file)) {
      Bitmap cover = book.cover(128);
      try {
        test.check(label, book.chapters.size() == 3 && (expected
            ? cover != null && cover.getWidth() == 128 && cover.getHeight() == 192
            : cover == null));
      } finally {
        if (cover != null) cover.recycle();
      }
    }
  }

  static void prepare(FeatureTest test, File file) throws Exception {
    write(file, "coverpng", "", "", "", "");
    expect(test, file, "EPUB 2 manifest ID resolves", true);
    write(file, "small", "<item id='main' properties='other cover-image' "
        + "media-type='image/jpeg' href='images/front%20art.jpg'/>", "", "", "");
    expect(test, file, "EPUB 3 cover property wins over conflicting metadata", true);
    write(file, "missing", "", GUIDE, IMAGE, "");
    expect(test, file, "Guide follows a relative image on a non-linear HTML page", true);
    write(file, "", "", GUIDE, "<img src='../images/broken.jpg'/>" + IMAGE, "");
    expect(test, file, "A broken image on the cover page allows another local reference", true);
    write(file, "images/broken.jpg", "", GUIDE, SVG, "");
    expect(test, file, "Invalid image falls back to SVG with a relative xlink", true);
    write(file, "jacket", "", "", "<svg><image href='../images/front%20art.jpg'/></svg>", "");
    expect(test, file, "Cover ID can identify a page with an SVG href", true);
    write(file, "", "<item id='cover' href='images/front%20art.jpg' media-type='image/jpeg'/>",
        "", "", "");
    expect(test, file, "Undeclared image explicitly named cover resolves", true);
    write(file, "", "", "", "", IMAGE);
    expect(test, file, "A portrait scan immediately after a notice is a last resort", true);
    write(file, "", "", "", "", "<img src='../images/mark.jpg'/>");
    expect(test, file, "A small logo and a later illustration are not covers", false);
    write(file, "", "", "", "", "<img src='../images/mark.jpg'/>" + IMAGE);
    expect(test, file, "A rejected logo does not hide the jacket on the same opening page", true);
    write(file, "", "", "", "", "<img role='presentation' src='../images/front%20art.jpg'/>");
    expect(test, file, "Decorative opening images do not become covers", false);
    write(file, "", "", "", "", "");
    try (Epub book = new Epub(file)) {
      EpubCover resolver = new EpubCover();
      resolver.navigation("OEBPS/nav.xhtml", Epub.xml(("<nav xmlns:epub='http://www.idpf.org/2007/ops'>"
          + "<a epub:type='cover' href='images/front%20art.jpg'>Jacket</a></nav>").getBytes("UTF-8")));
      Bitmap cover = resolver.load(book, 128);
      test.check("An EPUB 3 navigation landmark can identify the cover", cover != null);
      if (cover != null) cover.recycle();
    }
    write(file, "https://example.invalid/art.jpg", "", GUIDE,
        "<img src='//example.invalid/front.jpg'/>",
        String.join("", java.util.Collections.nCopies(10, "Long opening paragraph. ")) + IMAGE);
    expect(test, file, "Remote artwork and images inside prose are ignored", false);
    write(file, "", "<item id='graphic' href='images/front%20art.jpg' "
        + "properties='not-cover-image' media-type='image/jpeg'/>", GUIDE,
        new String(new char[132000]).replace('\0', ' ') + IMAGE, "");
    expect(test, file, "Oversized wrappers and partial property names are ignored", false);
    // Leave this metadata-only path case on the shelf for thumbnail and large-preview checks.
    write(file, "images/front%20art.jpg", "", "", "", "An opening line.");
    expect(test, file, "Cover meta accepts a file path with a different manifest ID", true);
  }
}
