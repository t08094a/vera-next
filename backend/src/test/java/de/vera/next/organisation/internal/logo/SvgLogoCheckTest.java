package de.vera.next.organisation.internal.logo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.organisation.LogoImage;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Positive list of SVG logos (022 FR-003, FR-006, research R2, R4; threats T-L1 to T-L4). */
class SvgLogoCheckTest {

  /** Generous maximum size for the tests. */
  private static final long MAX = 2_000_000L;

  /** A logo with gradient, symbol, clip, style and internal references is accepted unchanged. */
  @Test
  @DisplayName(
      "Gültiges SVG mit Verlauf, Symbol, Beschneidung und Stil wird unverändert angenommen")
  void acceptsLogo() {
    byte[] svg = TestLogos.file("logo.svg");

    LogoImage logo = LogoChecks.check(svg, MAX);

    assertThat(logo.type()).isEqualTo(LogoImage.Type.SVG);
    assertThat(logo.content()).isEqualTo(svg);
    assertThat(logo.width()).isEqualTo(300);
    assertThat(logo.height()).isEqualTo(120);
    assertThat(logo.sha256()).hasSize(64);
  }

  /** Editor data of Inkscape and metadata are not shown and accepted; size from the view box. */
  @Test
  @DisplayName("Inkscape-Datei mit Editor-Daten und Metadaten wird angenommen, Größe aus viewBox")
  void acceptsInkscape() {
    LogoImage logo = LogoChecks.check(TestLogos.file("inkscape.svg"), MAX);

    assertThat(logo.width()).isEqualTo(210);
    assertThat(logo.height()).isEqualTo(99);
  }

  /** An embedded PNG is accepted after the PNG check. */
  @Test
  @DisplayName("Eingebettetes PNG wird nach der PNG-Prüfung angenommen")
  void acceptsEmbeddedPng() {
    LogoImage logo = LogoChecks.check(TestLogos.svgWithPng(TestLogos.png(32, 32)), MAX);

    assertThat(logo.type()).isEqualTo(LogoImage.Type.SVG);
  }

  /**
   * Every attack file is refused with its reason (FR-003).
   *
   * @param file the test file
   * @param code the expected reason
   */
  @ParameterizedTest(name = "{0} → {1}")
  @CsvSource({
    "script.svg, FORBIDDEN_CONTENT",
    "onload.svg, FORBIDDEN_CONTENT",
    "foreignobject.svg, FORBIDDEN_CONTENT",
    "external-image.svg, FORBIDDEN_CONTENT",
    "external-use.svg, FORBIDDEN_CONTENT",
    "css-url.svg, FORBIDDEN_CONTENT",
    "css-import.svg, FORBIDDEN_CONTENT",
    "doctype.svg, FORBIDDEN_CONTENT",
    "billion-laughs.svg, FORBIDDEN_CONTENT",
    "processing-instruction.svg, FORBIDDEN_CONTENT",
    "animate.svg, FORBIDDEN_CONTENT",
    "text.svg, TEXT_NOT_ALLOWED",
    "html-root.svg, UNSUPPORTED_TYPE",
    "logo.svgz, UNSUPPORTED_TYPE",
    "no-size.svg, UNREADABLE",
    "huge.svg, UNREADABLE",
    "metadata-hidden.svg, FORBIDDEN_CONTENT",
    "metadata-script.svg, FORBIDDEN_CONTENT",
    "css-escape.svg, FORBIDDEN_CONTENT"
  })
  @DisplayName("Angriffs- und Fehldateien werden mit Grund abgelehnt")
  void refuses(String file, String code) {
    byte[] svg = TestLogos.file(file);

    assertThatThrownBy(() -> LogoChecks.check(svg, MAX))
        .isInstanceOfSatisfying(
            LogoRejectedException.class, refused -> assertThat(refused.code()).isEqualTo(code));
  }

  /** An embedded image other than PNG is refused. */
  @Test
  @DisplayName("Eingebettetes Bild außer PNG wird abgelehnt")
  void refusesOtherEmbeddedImage() {
    byte[] svg =
        ("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\">"
                + "<image href=\"data:image/svg+xml;base64,PHN2Zy8+\" width=\"9\" height=\"9\"/></svg>")
            .getBytes(StandardCharsets.UTF_8);

    assertThatThrownBy(() -> LogoChecks.check(svg, MAX))
        .isInstanceOfSatisfying(
            LogoRejectedException.class,
            refused -> assertThat(refused.code()).isEqualTo("FORBIDDEN_CONTENT"));
  }

  /** An embedded PNG with too many pixels is refused like a PNG logo (FR-006). */
  @Test
  @DisplayName("Eingebettetes PNG mit über 5.000 Bildpunkten wird abgelehnt")
  void refusesHugeEmbeddedPng() {
    byte[] svg = TestLogos.svgWithPng(TestLogos.png(5_001, 16));

    assertThatThrownBy(() -> LogoChecks.check(svg, MAX))
        .isInstanceOfSatisfying(
            LogoRejectedException.class,
            refused -> assertThat(refused.code()).isEqualTo("UNREADABLE"));
  }

  /** A file that is not UTF-8 is unreadable. */
  @Test
  @DisplayName("Datei ohne gültiges UTF-8 wird als nicht lesbar abgelehnt")
  void refusesMalformedUtf8() {
    byte[] svg = {'<', 's', 'v', 'g', (byte) 0xC3, (byte) 0x28, '>'};

    assertThatThrownBy(() -> LogoChecks.check(svg, MAX))
        .isInstanceOfSatisfying(
            LogoRejectedException.class,
            refused -> assertThat(refused.code()).isEqualTo("UNREADABLE"));
  }

  /** Sides of exactly 16 and 5,000 are accepted, 15 is refused (FR-006). */
  @Test
  @DisplayName("Grenzen der Abmessungen: 16 und 5.000 angenommen, 15 abgelehnt")
  void sideLimits() {
    assertThat(LogoChecks.check(svg(16, 5_000), MAX).height()).isEqualTo(5_000);
    assertThatThrownBy(() -> LogoChecks.check(svg(15, 100), MAX))
        .isInstanceOf(LogoRejectedException.class);
  }

  /**
   * A minimal SVG of the given size.
   *
   * @param width the width
   * @param height the height
   * @return the SVG
   */
  private static byte[] svg(int width, int height) {
    return ("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\""
            + width
            + "\" height=\""
            + height
            + "\"><rect width=\"1\" height=\"1\"/></svg>")
        .getBytes(StandardCharsets.UTF_8);
  }

  /** At most one embedded image, so that a check cannot decode many large images (review 022). */
  @Test
  @DisplayName("Mehr als ein eingebettetes Bild wird abgelehnt")
  void refusesSecondEmbeddedImage() {
    String image =
        "<image href=\"data:image/png;base64,"
            + java.util.Base64.getEncoder().encodeToString(TestLogos.png(32, 32))
            + "\" width=\"10\" height=\"10\"/>";
    byte[] svg =
        ("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\">"
                + image
                + image
                + "</svg>")
            .getBytes(StandardCharsets.UTF_8);

    assertThatThrownBy(() -> LogoChecks.check(svg, MAX))
        .isInstanceOfSatisfying(
            LogoRejectedException.class,
            refused -> assertThat(refused.code()).isEqualTo("FORBIDDEN_CONTENT"));
  }
}
