package de.vera.next.organisation.internal.logo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.organisation.LogoImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** PNG logos: recognized by content, sizes before decoding, written anew (022 FR-002, FR-006). */
class PngLogoCheckTest {

  /** Generous maximum size for the tests. */
  private static final long MAX = 2_000_000L;

  /** A PNG is accepted with its size and keeps its transparency. */
  @Test
  @DisplayName("PNG wird mit Abmessungen angenommen und behält die Transparenz")
  void acceptsPng() throws Exception {
    LogoImage logo = LogoChecks.check(TestLogos.png(120, 40), MAX);

    assertThat(logo.type()).isEqualTo(LogoImage.Type.PNG);
    assertThat(logo.width()).isEqualTo(120);
    assertThat(logo.height()).isEqualTo(40);
    BufferedImage image = ImageIO.read(new ByteArrayInputStream(logo.content()));
    assertThat(image.getColorModel().hasAlpha()).isTrue();
  }

  /** Text chunks such as an author are dropped when the PNG is written anew (FR-002). */
  @Test
  @DisplayName("Textblöcke (z. B. Autor) sind nach dem Neuschreiben entfernt")
  void dropsTextChunks() {
    byte[] upload = TestLogos.pngWithText("Max Mustermann");
    assertThat(new String(upload, StandardCharsets.ISO_8859_1)).contains("Max Mustermann");

    LogoImage logo = LogoChecks.check(upload, MAX);

    String written = new String(logo.content(), StandardCharsets.ISO_8859_1);
    assertThat(written).doesNotContain("Max Mustermann").doesNotContain("tEXt");
  }

  /** A PDF named like a PNG is no PNG (T-L5). */
  @Test
  @DisplayName("PDF mit Endung .png wird als falscher Typ abgelehnt")
  void refusesPdf() {
    assertThatThrownBy(() -> LogoChecks.check(TestLogos.file("pdf-as.png"), MAX))
        .isInstanceOfSatisfying(
            LogoRejectedException.class,
            refused -> assertThat(refused.code()).isEqualTo("UNSUPPORTED_TYPE"));
  }

  /** A damaged PNG is unreadable. */
  @Test
  @DisplayName("Beschädigtes PNG wird als nicht lesbar abgelehnt")
  void refusesCorrupt() {
    assertThatThrownBy(() -> LogoChecks.check(TestLogos.corruptPng(), MAX))
        .isInstanceOfSatisfying(
            LogoRejectedException.class,
            refused -> assertThat(refused.code()).isEqualTo("UNREADABLE"));
  }

  /** Sides below 16 or above 5,000 are refused; the limits themselves are accepted (FR-006). */
  @Test
  @DisplayName("Grenzen der Abmessungen: 16 und 5.000 angenommen, 15 und 5.001 abgelehnt")
  void sideLimits() {
    assertThat(LogoChecks.check(TestLogos.png(16, 16), MAX).width()).isEqualTo(16);
    assertThat(LogoChecks.check(TestLogos.png(5_000, 16), MAX).width()).isEqualTo(5_000);
    assertThatThrownBy(() -> LogoChecks.check(TestLogos.png(15, 16), MAX))
        .isInstanceOf(LogoRejectedException.class);
    assertThatThrownBy(() -> LogoChecks.check(TestLogos.png(5_001, 16), MAX))
        .isInstanceOfSatisfying(
            LogoRejectedException.class,
            refused -> assertThat(refused.code()).isEqualTo("UNREADABLE"));
  }

  /** A file above the maximum size is refused before anything is read (FR-002, FR-008). */
  @Test
  @DisplayName("Datei über der Höchstgröße wird abgelehnt, bevor sie gelesen wird")
  void refusesTooLarge() {
    byte[] png = TestLogos.png(64, 64);

    assertThatThrownBy(() -> LogoChecks.check(png, png.length - 1L))
        .isInstanceOfSatisfying(
            LogoRejectedException.class,
            refused -> assertThat(refused.code()).isEqualTo("TOO_LARGE"));
    assertThatThrownBy(() -> LogoChecks.check(new byte[2_000_001], Long.MAX_VALUE))
        .isInstanceOfSatisfying(
            LogoRejectedException.class,
            refused -> assertThat(refused.code()).isEqualTo("TOO_LARGE"));
  }

  /** An empty file is of no supported type. */
  @Test
  @DisplayName("Leere Datei wird als falscher Typ abgelehnt")
  void refusesEmpty() {
    assertThatThrownBy(() -> LogoChecks.check(new byte[0], MAX))
        .isInstanceOfSatisfying(
            LogoRejectedException.class,
            refused -> assertThat(refused.code()).isEqualTo("UNSUPPORTED_TYPE"));
  }
}
