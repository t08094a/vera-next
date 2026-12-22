package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateVersions.ClosedVersion;
import de.vera.next.mandate.internal.VersionSummary.Change;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The history of every position, group, room and building over all closed versions (020 FR-008;
 * research R5), derived from the stored summaries: added, changed or renamed, removed, each with
 * version and closing time. Removed elements keep the name of their removal.
 */
public final class VersionHistory {

  /** Utility class. */
  private VersionHistory() {}

  /** Kind of an element of the history. */
  public enum ItemKind {
    /** A position. */
    POSITION,
    /** A group or room. */
    GROUP,
    /** A building. */
    BUILDING
  }

  /**
   * One event of an element.
   *
   * @param versionNumber the version
   * @param closedAt when it was closed
   * @param change added, changed, renamed or removed
   */
  public record Event(int versionNumber, Instant closedAt, Change change) {}

  /**
   * The history of one element.
   *
   * @param kind the kind
   * @param id the ID
   * @param name the last known title or name
   * @param events the events, oldest first
   */
  public record Item(ItemKind kind, String id, String name, List<Event> events) {

    /**
     * Copies the events.
     *
     * @param kind kind
     * @param id ID
     * @param name name
     * @param events events
     */
    public Item {
      events = List.copyOf(events);
    }

    @Override
    public String toString() {
      return "Item[kind=" + kind + ", id=" + id + "]";
    }
  }

  /**
   * Derives the history.
   *
   * @param versions the closed versions with summaries, oldest first
   * @return one entry per element that ever appeared in a summary, in order of first appearance
   */
  static List<Item> of(List<ClosedVersion> versions) {
    Map<String, Builder> items = new LinkedHashMap<>();
    for (ClosedVersion closed : versions) {
      int number = closed.version().number();
      Instant at = closed.version().closedAt();
      VersionSummary summary = closed.summary();
      summary
          .positions()
          .forEach(change ->
              add(
                  items,
                  ItemKind.POSITION,
                  change.id(),
                  change.title(),
                  number,
                  at,
                  change.change()));
      summary
          .groups()
          .forEach(change ->
              add(items, ItemKind.GROUP, change.id(), change.name(), number, at, change.change()));
      summary
          .buildings()
          .forEach(change ->
              add(
                  items,
                  ItemKind.BUILDING,
                  change.id(),
                  change.name(),
                  number,
                  at,
                  change.change()));
    }
    return items.values().stream().map(Builder::build).toList();
  }

  /**
   * Adds an event of an element.
   *
   * @param items the elements so far
   * @param kind the kind
   * @param id the ID
   * @param name the name in this version
   * @param number the version
   * @param at the closing time
   * @param change the change
   */
  @SuppressWarnings("TooManyParameters") // the parts of one event
  private static void add(
      Map<String, Builder> items,
      ItemKind kind,
      String id,
      String name,
      int number,
      Instant at,
      Change change) {
    Builder builder = items.computeIfAbsent(kind + ":" + id, key -> new Builder(kind, id));
    builder.name = name;
    builder.events.add(new Event(number, at, change));
  }

  /** Collects the events of one element. */
  private static final class Builder {
    private final ItemKind kind;
    private final String id;
    private String name = "";
    private final List<Event> events = new ArrayList<>();

    /**
     * Starts an element.
     *
     * @param kind the kind
     * @param id the ID
     */
    Builder(ItemKind kind, String id) {
      this.kind = kind;
      this.id = id;
    }

    /**
     * The collected history.
     *
     * @return the item
     */
    Item build() {
      return new Item(kind, id, name, events);
    }
  }
}
