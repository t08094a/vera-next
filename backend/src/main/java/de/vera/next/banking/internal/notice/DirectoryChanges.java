package de.vera.next.banking.internal.notice;

import de.vera.next.banking.Bank;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/**
 * Changes of name, place or BIC of bank codes that both versions know (007 FR-017, R-20). New and
 * removed bank codes are usual in every version and not counted.
 *
 * @param count number of changed fields
 * @param first the first {@value #LISTED} changes by bank code
 */
public record DirectoryChanges(int count, List<Change> first) {

  /** Largest number of changes named in a notice. */
  public static final int LISTED = 20;

  /**
   * Creates the result with an unmodifiable copy of the changes.
   *
   * @param count number of changed fields
   * @param first the first changes
   */
  public DirectoryChanges {
    first = List.copyOf(first);
  }

  /**
   * Compares two versions.
   *
   * @param before the banks of the version known so far, by bank code
   * @param after the banks of the new version, by bank code
   * @return the changes of known bank codes
   */
  public static DirectoryChanges between(Map<String, Bank> before, Map<String, Bank> after) {
    int count = 0;
    List<Change> first = new ArrayList<>();
    for (Map.Entry<String, Bank> entry : new TreeMap<>(before).entrySet()) {
      Bank now = after.get(entry.getKey());
      if (now == null) {
        continue;
      }
      Bank was = entry.getValue();
      for (Change change :
          List.of(
              new Change(was.bankCode(), Field.NAME, was.name(), now.name()),
              new Change(was.bankCode(), Field.PLACE, was.place(), now.place()),
              new Change(was.bankCode(), Field.BIC, text(was.bic()), text(now.bic())))) {
        if (!change.before().equals(change.after())) {
          count++;
          if (first.size() < LISTED) {
            first.add(change);
          }
        }
      }
    }
    return new DirectoryChanges(count, first);
  }

  /**
   * Returns a BIC as text; a missing BIC is empty.
   *
   * @param bic the BIC or {@code null}
   * @return the text
   */
  private static String text(@Nullable String bic) {
    return Objects.requireNonNullElse(bic, "");
  }

  /** The changed field. */
  public enum Field {
    /** Short name. */
    NAME,
    /** Place. */
    PLACE,
    /** BIC. */
    BIC
  }

  /**
   * One changed field of a bank code.
   *
   * @param bankCode the bank code
   * @param field the field
   * @param before the value so far, empty for a missing BIC
   * @param after the new value, empty for a missing BIC
   */
  public record Change(String bankCode, Field field, String before, String after) {}
}
