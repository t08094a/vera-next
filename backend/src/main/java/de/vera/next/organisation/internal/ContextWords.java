package de.vera.next.organisation.internal;

import de.vera.next.identity.ContextWordSource;
import de.vera.next.organisation.PublicOrganisation;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Context words from the name and short name of the organisation (006 FR-015, research R7).
 *
 * <p>Words are split at every character that is neither letter nor digit; words with at least
 * {@value #MIN_LENGTH} code points count, except the documented filler words. The short name also
 * counts as a whole. Every word with an umlaut or ß additionally counts in its transcription (ä =
 * ae), as the documented list does by hand. The words are read from the database at every password
 * check, so a change applies at once; existing passwords are not affected.
 */
@Component
class ContextWords implements ContextWordSource {

  /** Fewest code points of a context word. */
  static final int MIN_LENGTH = 4;

  /** Class path resource with the filler words. */
  private static final String FILLER_WORDS = "/organisation/filler-words.txt";

  /** Separators between words. */
  private static final Pattern SEPARATOR = Pattern.compile("[^\\p{L}\\p{Nd}]+");

  private final OrganisationStore store;
  private final Set<String> fillerWords;

  /**
   * Creates the component.
   *
   * @param store the organisation
   */
  ContextWords(OrganisationStore store) {
    this.store = store;
    this.fillerWords = loadFillerWords();
  }

  /**
   * Returns the words of the current organisation.
   *
   * @return lower-case words; empty without organisation
   */
  @Override
  public Set<String> contextWords() {
    return store.current().map(this::wordsOf).orElse(Set.of());
  }

  /**
   * Derives the words of an organisation.
   *
   * @param organisation the organisation
   * @return lower-case words with transcriptions
   */
  Set<String> wordsOf(PublicOrganisation organisation) {
    Set<String> words = new LinkedHashSet<>();
    String shortName = lower(organisation.shortName());
    if (counts(shortName)) {
      words.add(shortName);
    }
    for (String text : new String[] {organisation.name(), organisation.shortName()}) {
      for (String word : SEPARATOR.splitAsStream(lower(text)).toList()) {
        if (counts(word) && !fillerWords.contains(word)) {
          words.add(word);
        }
      }
    }
    Set<String> transcribed =
        words.stream().map(ContextWords::transcribe).collect(Collectors.toSet());
    words.addAll(transcribed);
    return Set.copyOf(words);
  }

  /**
   * Tells whether a word is long enough.
   *
   * @param word the word
   * @return {@code true} with at least {@value #MIN_LENGTH} code points
   */
  private static boolean counts(String word) {
    return word.codePointCount(0, word.length()) >= MIN_LENGTH;
  }

  /**
   * Lower-cases a text independent of the locale.
   *
   * @param text the text
   * @return the text in lower case
   */
  private static String lower(String text) {
    return text.toLowerCase(Locale.ROOT);
  }

  /**
   * Transcribes umlauts and ß.
   *
   * @param word a lower-case word
   * @return the word with ä, ö, ü, ß as ae, oe, ue, ss
   */
  static String transcribe(String word) {
    return word.replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
  }

  /**
   * Reads the documented filler words.
   *
   * @return the words in lower case
   */
  private static Set<String> loadFillerWords() {
    try (InputStream stream = ContextWords.class.getResourceAsStream(FILLER_WORDS)) {
      if (stream == null) {
        throw new IllegalStateException("Missing " + FILLER_WORDS);
      }
      return new String(stream.readAllBytes(), StandardCharsets.UTF_8)
          .lines()
          .map(String::strip)
          .filter(line -> !line.isEmpty() && !line.startsWith("#"))
          .map(ContextWords::lower)
          .collect(Collectors.toUnmodifiableSet());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
