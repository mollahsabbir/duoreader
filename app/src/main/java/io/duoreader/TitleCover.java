package io.duoreader;

import android.graphics.*;
import android.text.*;

/** A typeset jacket drawn at shelf or preview size without storing a bitmap. */
final class TitleCover {
  private static final int[][] COLORS = {
    {0xff183d40, 0xff8ebaae, 0xfff2ba68}, {0xff352748, 0xffbe96ae, 0xffffc787},
    {0xff172c4c, 0xff7395bb, 0xfff0ce8c}, {0xff773f34, 0xffd09571, 0xffffdb95},
    {0xff363e2e, 0xffadbb86, 0xfff0c883}, {0xff542739, 0xffc48083, 0xffffca89}
  };
  private static final int PAPER = 0xfffff5df;

  private static StaticLayout label(String text, TextPaint p, int maxLines) {
    return StaticLayout.Builder.obtain(text, 0, text.length(), p, 202)
        .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false)
        .setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).build();
  }

  static void draw(Canvas c, float width, String title, Library.Entry entry) {
    if (title.trim().isEmpty() || "Untitled".equalsIgnoreCase(title.trim()))
      title = entry.name.replaceFirst("\\.[^.]+$", "");
    int seed = title.hashCode() & Integer.MAX_VALUE;
    int[] colors = COLORS[seed % COLORS.length];
    c.save();
    c.scale(width / 240, width / 240);
    c.clipRect(0, 0, 240, 360);
    c.drawColor(colors[0]);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    // A small landscape of a sun and overlapping ridges, varied by title.
    int sun = 90 + (seed / 7) % 61;
    p.setColor(colors[2]);
    c.drawCircle(sun, 87, 32, p);
    p.setColor(colors[1]);
    c.drawOval(45, 96, 193, 173, p);
    p.setColor(colors[0]);
    c.drawOval(15, 109, 161, 170, p);
    c.drawRect(0, 123, 240, 175, p);
    p.setColor(colors[2]);
    p.setStrokeWidth(1.4f);
    c.drawLine(45, 123, 195, 123, p);
    p.setStyle(Paint.Style.STROKE);
    c.drawRect(10, 10, 230, 350, p);
    TextPaint type = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    type.setColor(PAPER);
    type.setTypeface(Typeface.create("serif", Typeface.BOLD));
    StaticLayout name;
    int size = 32;
    do {
      type.setTextSize(size);
      name = label(title, type, 5);
      size -= 2;
    } while (size >= 16 && (name.getHeight() > 130
        || name.getEllipsisCount(name.getLineCount() - 1) > 0));
    c.save();
    c.translate(19, 212 - name.getHeight() / 2f);
    name.draw(c);
    c.restore();
    String author = entry.author.trim();
    if (author.isEmpty() || author.equalsIgnoreCase("Unknown author")) {
      c.drawLine(92, 311, 148, 311, p);
    } else {
      type.setTypeface(Typeface.create("sans-serif-medium", 0));
      type.setTextSize(15);
      type.setLetterSpacing(.06f);
      type.setColor(colors[2]);
      StaticLayout by = label(author, type, 2);
      c.translate(19, 310 - by.getHeight() / 2f);
      by.draw(c);
    }
    c.restore();
  }
}
