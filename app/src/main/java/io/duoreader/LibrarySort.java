package io.duoreader;

import android.os.CancellationSignal;
import io.duoreader.Library.Entry;
import java.util.Comparator;
import java.util.List;

enum LibrarySort implements Comparator<Entry> {
  NAME("File name (A–Z)"),
  NAME_DESC("File name (Z–A)"),
  OPENED("Recently opened"),
  MODIFIED("Recently modified"),
  TYPE("File type");

  final String label;

  LibrarySort(String label) {
    this.label = label;
  }

  static LibrarySort stored(String id) {
    for (LibrarySort order : values()) if (order.name().equals(id)) return order;
    return NAME;
  }

  void order(List<Entry> entries, BookStateStore state, CancellationSignal cancellation) {
    if (this == OPENED) {
      for (Entry entry : entries) {
        if (cancellation != null) cancellation.throwIfCanceled();
        if (!entry.folder) entry.lastOpened = state.lastOpened(entry.uri);
      }
    }
    entries.sort(this);
  }

  @Override
  public int compare(Entry a, Entry b) {
    if (a.folder != b.folder) return a.folder ? -1 : 1;
    int order = 0;
    if (this == OPENED) order = Long.compare(b.lastOpened, a.lastOpened);
    else if (this == MODIFIED) order = Long.compare(b.modified, a.modified);
    else if (this == TYPE && !a.folder)
      order = DocumentFormat.of(a.name).name().compareTo(DocumentFormat.of(b.name).name());
    if (order != 0) return order;
    order = a.name.compareToIgnoreCase(b.name);
    if (order == 0) order = a.name.compareTo(b.name);
    if (order == 0) return a.uri.compareTo(b.uri);
    return this == NAME_DESC ? -order : order;
  }
}
