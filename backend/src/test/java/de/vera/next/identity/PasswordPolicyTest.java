package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.PasswordPolicy;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Rules for own passwords (tasks.md T036, FR-006, FR-008, FR-054, research R4). */
class PasswordPolicyTest {

  private final PasswordPolicy policy =
      new PasswordPolicy(List.of("vera", "brandversicherung", "vertrauensperson"));

  /** 15 code points are enough, 14 are not. */
  @Test
  @DisplayName("mindestens 15 Zeichen")
  void needsFifteenCodePoints() {
    assertThat(policy.check("a".repeat(14) + "b", "vp.anna")).isEmpty();
    assertThat(policy.check("abcdefghijklmn", "vp.anna")).contains("TOO_SHORT");
  }

  /** Length counts code points, so characters outside the BMP count once. */
  @Test
  @DisplayName("Länge in Codepoints, auch bei Emoji")
  void countsCodePoints() {
    String fourteenEmoji = "😀".repeat(14);

    assertThat(fourteenEmoji.length()).isEqualTo(28);
    assertThat(policy.check(fourteenEmoji, "vp.anna")).contains("TOO_SHORT");
    assertThat(policy.check(fourteenEmoji + "😀", "vp.anna")).isEmpty();
  }

  /** Up to 128 code points are allowed, more are not (FR-006: at least 64 possible). */
  @Test
  @DisplayName("bis 128 Zeichen erlaubt, darüber nicht")
  void allowsUpTo128() {
    assertThat(policy.check("x".repeat(128), "vp.anna")).isEmpty();
    assertThat(policy.check("x".repeat(129), "vp.anna")).contains("TOO_LONG");
  }

  /**
   * Spaces, umlauts and all printable characters are allowed; there are no composition rules.
   *
   * @param password an allowed password
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "nur kleinbuchstaben und leerzeichen",
        "Grüße aus Großwaldstadt ä ö ü ß",
        "               x",
        "aaaaaaaaaaaaaaa",
        "!\"§$%&/()=?`´*'_:;><|^°"
      })
  @DisplayName("Leerzeichen, Umlaute, Sonderzeichen; keine Zusammensetzungsregeln")
  void allowsAnyPrintableCharacters(String password) {
    assertThat(policy.check(password, "vp.anna")).isEmpty();
  }

  /** The password is checked exactly as entered: no trimming, no normalization. */
  @Test
  @DisplayName("Prüfung unverändert, ohne Kürzen oder Normalisieren")
  void checksUnchanged() {
    String withSpaces = "  vierzehn ze  ";

    assertThat(withSpaces.strip()).hasSizeLessThan(15);
    assertThat(policy.check(withSpaces, "vp.anna")).isEmpty();
  }

  /** The user name inside the password is rejected, regardless of case. */
  @Test
  @DisplayName("Benutzerkennung im Passwort abgewiesen")
  void rejectsUsername() {
    assertThat(policy.check("mein-VP.ANNA-passwort", "vp.anna")).contains("CONTAINS_USERNAME");
  }

  /** Words of the documented context list are rejected, regardless of case. */
  @Test
  @DisplayName("Kontextwort im Passwort abgewiesen")
  void rejectsContextWord() {
    assertThat(policy.check("Meine Brandversicherung 2026", "vp.anna"))
        .contains("CONTAINS_CONTEXT_WORD");
    assertThat(policy.check("Vera ist toll und lang", "vp.anna")).contains("CONTAINS_CONTEXT_WORD");
  }

  /** The production list of context words is loaded from the class path. */
  @Test
  @DisplayName("Kontextwörter aus der dokumentierten Liste")
  void loadsDocumentedList() {
    PasswordPolicy documented = PasswordPolicy.withDocumentedContextWords();

    Optional<String> result = documented.check("Passwort für die Brandversicherung", "vp.anna");

    assertThat(result).contains("CONTAINS_CONTEXT_WORD");
  }

  /** Words of the organisation are checked like the documented list, asked for at every check. */
  @Test
  @DisplayName("006: Wörter der Organisation abgewiesen, Änderung gilt sofort")
  void rejectsWordsOfTheOrganisation() {
    java.util.concurrent.atomic.AtomicReference<java.util.Set<String>> words =
        new java.util.concurrent.atomic.AtomicReference<>(java.util.Set.of("musterverein"));
    PasswordPolicy withOrganisation = new PasswordPolicy(List.of("vera"), words::get);

    assertThat(withOrganisation.check("MusterVerein2026!x-lang", "vp.anna"))
        .contains("CONTAINS_CONTEXT_WORD");
    assertThat(withOrganisation.check("Sturmwarnung-2026!x", "vp.anna")).isEmpty();

    words.set(java.util.Set.of("sturm"));

    assertThat(withOrganisation.check("Sturmwarnung-2026!x", "vp.anna"))
        .contains("CONTAINS_CONTEXT_WORD");
    assertThat(withOrganisation.check("MusterVerein2026!x-lang", "vp.anna")).isEmpty();
  }
}
