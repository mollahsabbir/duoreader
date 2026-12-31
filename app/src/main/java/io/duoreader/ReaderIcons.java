package io.duoreader;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.text.*;
import android.text.style.ImageSpan;

/** Small native vector marks, also rendered inside Android's text-selection toolbar. */
public final class ReaderIcons {
  public static String action(String label) {
    if (label.equals("Continue reading") || label.equals("Resume")) return "resume";
    if (label.equals("Sort") || label.startsWith("Sort books")) return "sort";
    if (label.equals("Menu")) return "menu";
    if (label.equals("Switch to list")) return "contents";
    if (label.equals("Switch to covers")) return "grid";
    if (label.equals("Close app")) return "power";
    if (label.equals("Back") || label.equals("Library")) return "back";
    if (label.equals("Open") || label.startsWith("Go to")) return "open";
    if (label.startsWith("Change collection icon")) return "palette";
    if (label.startsWith("Choose ") || label.equals("Use app book folder")
        || label.equals("Parent collection")) return "folder";
    if (label.startsWith("Refresh") || label.startsWith("Reload")) return "refresh";
    if (label.startsWith("Manage selected")) return "manage";
    if (label.startsWith("Import")) return "import";
    if (label.startsWith("Rename")) return "edit";
    if (label.startsWith("Preferences")) return "settings";
    if (label.equals("Screen layout")) return "display";
    if (label.equals("Text size by screen")) return "type-size";
    if (label.startsWith("Library theme") || label.startsWith("Page color")) return "palette";
    if (label.startsWith("Keep screens awake")) return "awake";
    if (label.startsWith("Brightness")) return "sun";
    if (label.startsWith("Bookmark") || label.startsWith("Remove bookmark")) return "bookmark";
    if (label.equals("Highlights")) return "highlight";
    if (label.equals("Browse other screen")) return "display";
    if (label.startsWith("Select passage")) return "select-all";
    if (label.startsWith("Reading buttons")) return "keys";
    if (label.startsWith("Page animations")) return "motion";
    if (label.equals("Button guide")) return "help";
    if (label.startsWith("Save")) return "save";
    if (label.equals("Contents") || label.equals("Pages")) return "contents";
    if (label.equals("Search")) return "search";
    if (label.startsWith("Change highlight color")) return "palette";
    if (label.startsWith("Delete")) return "delete";
    if (label.startsWith("Edit")) return "edit";
    if (label.startsWith("Copy")) return "copy";
    if (label.startsWith("Paste")) return "paste";
    if (label.contains("dictionary")) return "dictionary";
    if (label.contains("note") || label.contains("passage")) return "note";
    if (label.startsWith("Move")) return "move";
    if (label.startsWith("Create") || label.startsWith("New")) return "add";
    return null;
  }

  public static Drawable icon(String kind, int color, int size) {
    Icon d = new Icon(kind, color);
    d.setBounds(0, 0, size, size);
    return d;
  }

  public static CharSequence title(Context context, String kind, String label, int color) {
    int size = Math.round(17 * context.getResources().getDisplayMetrics().density);
    SpannableString title = new SpannableString("\ufffc " + label);
    title.setSpan(
        new ImageSpan(icon(kind, color, size), ImageSpan.ALIGN_BASELINE),
        0,
        1,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    return title;
  }

  private static final class Icon extends Drawable {
    final String kind;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final int color;

    Icon(String kind, int color) {
      this.kind = kind;
      this.color = color;
    }

    private void line(Canvas canvas, float... points) {
      Path path = new Path();
      path.moveTo(points[0], points[1]);
      for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
      canvas.drawPath(path, paint);
    }

    public void draw(Canvas canvas) {
      canvas.save();
      canvas.translate(getBounds().left, getBounds().top);
      canvas.scale(getBounds().width() / 24f, getBounds().height() / 24f);
      paint.setColor(color);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(1.7f);
      paint.setStrokeJoin(Paint.Join.ROUND);
      paint.setStrokeCap(Paint.Cap.ROUND);
      Path p = new Path();
      if (kind.equals("check")) {
        line(canvas, 4, 12, 10, 18, 21, 5);
      } else if (kind.equals("motion")) {
        line(canvas, 8, 3, 21, 3, 21, 14, 14, 21, 8, 21, 8, 3);
        line(canvas, 14, 21, 14, 14, 21, 14);
        line(canvas, 2, 8, 5, 8);
        line(canvas, 1, 12, 5, 12);
        line(canvas, 3, 16, 5, 16);
      } else if (kind.equals("grid")) {
        for (int x : new int[] {3, 14})
          for (int y : new int[] {3, 14})
            canvas.drawRoundRect(x, y, x + 7, y + 7, 1, 1, paint);
      } else if (kind.equals("resume")) {
        canvas.drawCircle(12, 12, 9, paint);
        paint.setStyle(Paint.Style.FILL);
        line(canvas, 10, 7, 17, 12, 10, 17, 10, 7);
      } else if (kind.equals("sort")) {
        line(canvas, 3, 5, 15, 5);
        line(canvas, 3, 11, 12, 11);
        line(canvas, 3, 17, 9, 17);
        line(canvas, 18, 4, 18, 20);
        line(canvas, 14, 16, 18, 20, 22, 16);
      } else if (kind.equals("menu") || kind.equals("contents")) {
        for (int y = 6; y <= 18; y += 6) {
          if (kind.equals("contents")) canvas.drawCircle(4, y, .65f, paint);
          line(canvas, kind.equals("contents") ? 9 : 3, y, 21, y);
        }
      } else if (kind.equals("more")) {
        paint.setStyle(Paint.Style.FILL);
        for (int y = 5; y <= 19; y += 7) canvas.drawCircle(12, y, 1.65f, paint);
      } else if (kind.equals("chevron")) {
        line(canvas, 15, 4, 7, 12, 15, 20);
      } else if (kind.equals("back")) {
        line(canvas, 10, 5, 3, 12, 10, 19);
        line(canvas, 3, 12, 21, 12);
      } else if (kind.equals("search")) {
        canvas.drawCircle(10, 10, 7, paint);
        line(canvas, 15, 15, 21, 21);
      } else if (kind.equals("folder") || kind.equals("open")) {
        line(canvas, 2, 19, 2, 5, 9, 5, 12, 8, 21, 8, 21, 19, 2, 19);
        line(canvas, 2, 10, 21, 10);
      } else if (kind.equals("import")) {
        line(canvas, 12, 3, 12, 15);
        line(canvas, 7, 10, 12, 15, 17, 10);
        line(canvas, 3, 15, 3, 20, 21, 20, 21, 15);
      } else if (kind.equals("refresh")) {
        canvas.drawArc(4, 4, 20, 20, -50, 290, false, paint);
        line(canvas, 12, 7, 18, 7, 18, 1);
      } else if (kind.equals("power")) {
        canvas.drawArc(4, 4, 20, 20, -53, 286, false, paint);
        line(canvas, 12, 2, 12, 12);
      } else if (kind.equals("manage")) {
        canvas.drawRoundRect(3, 3, 21, 21, 3, 3, paint);
        for (int x = 7; x <= 17; x += 5) canvas.drawCircle(x, 12, .7f, paint);
      } else if (kind.equals("settings")) {
        for (int y = 5; y <= 19; y += 7) {
          int x = y == 12 ? 16 : 8;
          line(canvas, 3, y, x - 2, y);
          canvas.drawCircle(x, y, 2, paint);
          line(canvas, x + 2, y, 21, y);
        }
      } else if (kind.equals("sun")) {
        canvas.drawCircle(12, 12, 5, paint);
        for (int i = 0; i < 8; i++) {
          line(canvas, 12, 2, 12, 4);
          canvas.rotate(45, 12, 12);
        }
      } else if (kind.equals("display")) {
        canvas.drawRoundRect(2, 3, 11, 21, 1, 1, paint);
        canvas.drawRoundRect(14, 6, 22, 18, 1, 1, paint);
      } else if (kind.equals("type-size")) {
        line(canvas, 2, 19, 5.5f, 10, 9, 19);
        line(canvas, 4, 16, 7, 16);
        line(canvas, 11, 19, 16.5f, 5, 22, 19);
        line(canvas, 13, 15, 20, 15);
      } else if (kind.equals("awake")) {
        p.moveTo(2, 12);
        p.cubicTo(7, 3, 17, 3, 22, 12);
        p.cubicTo(17, 21, 7, 21, 2, 12);
        canvas.drawPath(p, paint);
        canvas.drawCircle(12, 12, 3, paint);
      } else if (kind.equals("bookmark")) {
        line(canvas, 5, 21, 5, 3, 19, 3, 19, 21, 12, 16, 5, 21);
      } else if (kind.equals("highlight")) {
        line(canvas, 6, 13, 16, 3, 21, 8, 11, 18, 6, 13);
        line(canvas, 7, 14, 3, 18, 8, 18, 10, 17);
        line(canvas, 3, 21, 21, 21);
      } else if (kind.equals("keys")) {
        canvas.drawRoundRect(2, 5, 22, 19, 2, 2, paint);
        for (int x = 6; x <= 18; x += 4) {
          canvas.drawPoint(x, 9, paint);
          canvas.drawPoint(x, 12, paint);
        }
        line(canvas, 8, 16, 16, 16);
      } else if (kind.equals("help")) {
        canvas.drawCircle(12, 12, 9, paint);
        canvas.drawArc(9, 6, 15, 12, 180, 270, false, paint);
        line(canvas, 12, 12, 12, 14);
        canvas.drawPoint(12, 17, paint);
      } else if (kind.equals("save")) {
        line(canvas, 3, 3, 17, 3, 21, 7, 21, 21, 3, 21, 3, 3);
        canvas.drawRect(7, 3, 15, 9, paint);
        canvas.drawRect(7, 14, 17, 21, paint);
      } else if (kind.equals("palette")) {
        p.moveTo(20, 15);
        p.cubicTo(23, 8, 17, 2, 11, 3);
        p.cubicTo(3, 3, 0, 13, 5, 18);
        p.cubicTo(9, 23, 15, 23, 14, 18);
        p.cubicTo(13, 14, 17, 15, 20, 15);
        p.close();
        canvas.drawPath(p, paint);
        for (float[] dot : new float[][] {{6, 11}, {9, 7}, {14, 6}, {18, 10}})
          canvas.drawCircle(dot[0], dot[1], .8f, paint);
      } else if (kind.equals("delete")) {
        canvas.drawLine(3, 6, 21, 6, paint);
        canvas.drawRoundRect(6, 6, 18, 22, 1, 1, paint);
        canvas.drawRect(9, 2, 15, 6, paint);
        canvas.drawLine(10, 10, 10, 18, paint);
        canvas.drawLine(14, 10, 14, 18, paint);
      } else if (kind.equals("edit")) {
        p.moveTo(4, 16);
        p.lineTo(16, 4);
        p.lineTo(21, 9);
        p.lineTo(9, 21);
        p.lineTo(3, 22);
        p.close();
        canvas.drawPath(p, paint);
        canvas.drawLine(13, 7, 18, 12, paint);
      } else if (kind.equals("add")) {
        canvas.drawLine(12, 4, 12, 20, paint);
        canvas.drawLine(4, 12, 20, 12, paint);
      } else if (kind.equals("move")) {
        canvas.drawLine(3, 12, 21, 12, paint);
        canvas.drawLine(15, 6, 21, 12, paint);
        canvas.drawLine(15, 18, 21, 12, paint);
      } else if (kind.startsWith("align-")) {
        int align = Integer.parseInt(kind.substring(6));
        for (int line = 0; line < 4; line++) {
          float start = align == 2 && line % 2 != 0 ? 8 : 3;
          float end = align == 0 && line % 2 != 0 ? 16 : 21;
          canvas.drawLine(start, 5 + line * 5, end, 5 + line * 5, paint);
        }
      } else if (kind.startsWith("rotate-")) {
        canvas.rotate(90 - Integer.parseInt(kind.substring(7)), 12, 12);
        canvas.drawRoundRect(3, 2, 21, 15, 2, 2, paint);
        canvas.drawLine(12, 3, 12, 14, paint);
        line(canvas, 12, 18, 12, 22);
        line(canvas, 10, 20, 14, 20);
      } else if (kind.equals("copy")) {
        canvas.drawRoundRect(8, 8, 21, 21, 1.5f, 1.5f, paint);
        p.moveTo(16, 5);
        p.lineTo(16, 3);
        p.lineTo(3, 3);
        p.lineTo(3, 16);
        p.lineTo(5, 16);
        canvas.drawPath(p, paint);
      } else if (kind.equals("paste")) {
        canvas.drawRoundRect(5, 4, 20, 22, 1.5f, 1.5f, paint);
        canvas.drawRoundRect(9, 2, 16, 7, 1, 1, paint);
        canvas.drawLine(9, 12, 16, 12, paint);
        canvas.drawLine(9, 16, 16, 16, paint);
      } else if (kind.equals("select-all")) {
        paint.setPathEffect(new DashPathEffect(new float[] {2, 2}, 0));
        canvas.drawRect(2, 2, 22, 22, paint);
        paint.setPathEffect(null);
        canvas.drawLine(6, 8, 18, 8, paint);
        canvas.drawLine(6, 12, 18, 12, paint);
        canvas.drawLine(6, 16, 18, 16, paint);
      } else if (kind.equals("dictionary")) {
        p.moveTo(12, 6);
        p.cubicTo(8, 3, 4, 4, 2, 5);
        p.lineTo(2, 20);
        p.cubicTo(6, 18, 9, 18, 12, 21);
        p.cubicTo(15, 18, 18, 18, 22, 20);
        p.lineTo(22, 5);
        p.cubicTo(18, 4, 15, 3, 12, 6);
        p.lineTo(12, 21);
        canvas.drawPath(p, paint);
        canvas.drawLine(5, 8, 9, 9, paint);
        canvas.drawLine(15, 9, 19, 8, paint);
      } else {
        p.moveTo(4, 3);
        p.lineTo(15, 3);
        p.lineTo(21, 9);
        p.lineTo(21, 21);
        p.lineTo(4, 21);
        p.close();
        p.moveTo(15, 3);
        p.lineTo(15, 9);
        p.lineTo(21, 9);
        canvas.drawPath(p, paint);
        canvas.drawLine(8, 13, 17, 13, paint);
        canvas.drawLine(8, 17, 15, 17, paint);
      }
      canvas.restore();
    }

    public void setAlpha(int alpha) {
      paint.setAlpha(alpha);
    }

    public void setColorFilter(ColorFilter filter) {
      paint.setColorFilter(filter);
    }

    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }
}
