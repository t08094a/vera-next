package de.vera.next.identity.internal;

import de.vera.next.identity.ContextWordSource;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Rules for own passwords (FR-006, FR-008, FR-054, research R4).
 *
 * <p>15 to 128 code points, checked exactly as entered: no trimming, no Unicode normalization, no
 * composition rules. Rejected are passwords that contain the user name or a word of the documented
 * list {@code identity/context-words.txt} or a word of the {@link ContextWordSource} (006 FR-015).
 * The start password and compromised passwords are checked by the caller, because they need the
 * stored hash and a network service.
 */
public final class PasswordPolicy {

  /** Minimum length in code points (FR-006). */
  public static final int MIN_LENGTH = 15;

  /** Maximum length in code points; at least 64 must be possible (FR-006). */
  public static final int MAX_LENGTH = 128;

  /** Class path resource with the context words, one per line, {@code #} for comments. */
  private static final String CONTEXT_WORDS = "/identity/context-words.txt";

  private final List<String> contextWords;

  private final ContextWordSource additionalWords;

  /**
   * Creates the policy without additional context words.
   *
   * @param contextWords words that must not appear in a password, any case
   */
  public PasswordPolicy(List<String> contextWords) {
    this(contextWords, Set::of);
  }

  /**
   * Creates the policy.
   *
   * @param contextWords words that must not appear in a password, any case
   * @param additionalWords further words, asked for at every check, so that a changed organisation
   *     applies at once (006 FR-015)
   */
  public PasswordPolicy(List<String> contextWords, ContextWordSource additionalWords) {
    this.contextWords = contextWords.stream().map(word -> word.toLowerCase(Locale.ROOT)).toList();
    this.additionalWords = additionalWords;
  }

  /**
   * Creates the policy with the documented list of context words.
   *
   * @return the policy
   */
  public static PasswordPolicy withDocumentedContextWords() {
    return withDocumentedContextWords(Set::of);
  }

  /**
   * Creates the policy with the documented list of context words and further words.
   *
   * @param additionalWords further words, for example those of the organisation
   * @return the policy
   */
  public static PasswordPolicy withDocumentedContextWords(ContextWordSource additionalWords) {
    try (InputStream stream = PasswordPolicy.class.getResourceAsStream(CONTEXT_WORDS)) {
      if (stream == null) {
        throw new IllegalStateException("Missing " + CONTEXT_WORDS);
      }
      List<String> words =
          new String(stream.readAllBytes(), StandardCharsets.UTF_8)
              .lines()
              .map(String::strip)
              .filter(line -> !line.isEmpty() && !line.startsWith("#"))
              .toList();
      return new PasswordPolicy(words, additionalWords);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Checks a password.
   *
   * @param password the password exactly as entered
   * @param username the user name of the account
   * @return the error code, or empty if the password is acceptable
   */
  public Optional<String> check(String password, String username) {
    int length = password.codePointCount(0, password.length());
    if (length < MIN_LENGTH) {
      return Optional.of("TOO_SHORT");
    }
    if (length > MAX_LENGTH) {
      return Optional.of("TOO_LONG");
    }
    String lower = password.toLowerCase(Locale.ROOT);
    if (lower.contains(username.toLowerCase(Locale.ROOT))) {
      return Optional.of("CONTAINS_USERNAME");
    }
    if (containsAny(lower, contextWords) || containsAny(lower, additionalWords.contextWords())) {
      return Optional.of("CONTAINS_CONTEXT_WORD");
    }
    return Optional.empty();
  }

  /**
   * Tells whether the password contains one of the words.
   *
   * @param lowerPassword the password in lower case
   * @param words the context words, any case
   * @return {@code true} if one word is part of the password
   */
  private static boolean containsAny(String lowerPassword, Collection<String> words) {
    for (String word : words) {
      if (!word.isEmpty() && lowerPassword.contains(word.toLowerCase(Locale.ROOT))) {
        return true;
      }
    }
    return false;
  }
}
