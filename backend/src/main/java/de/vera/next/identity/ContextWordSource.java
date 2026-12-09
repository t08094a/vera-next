package de.vera.next.identity;

import java.util.Set;

/**
 * Additional context words that must not appear in a password (001 FR-054, 006 FR-015, research
 * R7).
 *
 * <p>The module {@code organisation} implements this port with the words of the name and short name
 * of the organisation. The words are compared like those of {@code identity/context-words.txt}: as
 * part of the password, without regard to case. Without an implementation (only in module tests of
 * {@code identity}) there are no additional words.
 */
public interface ContextWordSource {

  /**
   * Returns the current additional context words.
   *
   * @return lower-case words; empty if there are none
   */
  Set<String> contextWords();
}
