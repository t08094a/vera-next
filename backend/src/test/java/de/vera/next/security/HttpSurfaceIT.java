package de.vera.next.security;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Exposed surface of the application for a logged in trusted person (tasks.md T121; ASVS 3.4.2,
 * 13.4.1, 13.4.4, 13.4.5).
 *
 * <p>No cross-origin sharing, no TRACE, no monitoring, documentation or repository paths.
 */
class HttpSurfaceIT extends MandateIntegrationTest {

  /** Paths that must not exist in the application. */
  private static final List<String> HIDDEN =
      List.of(
          "/actuator",
          "/actuator/env",
          "/actuator/health",
          "/actuator/prometheus",
          "/v3/api-docs",
          "/swagger-ui.html",
          "/.git/config",
          "/.env",
          "/assets/");

  /** Even with two factors none of these paths answers with content. */
  @Test
  @DisplayName("keine Überwachungs-, Doku- oder Repository-Pfade")
  void hidesInternalPaths() throws Exception {
    TrustedPerson person = loggedIn();
    for (String path : HIDDEN) {
      MvcResult result = get(person, path);
      // 403 from deny-by-default for paths outside the allowlist, 404 for unknown page paths.
      assertThat(result.getResponse().getStatus()).as(path).isIn(403, 404);
      assertThat(body(result)).as(path).doesNotContain("\"_links\"").doesNotContain("[core]");
    }
  }

  /**
   * The routes of the account creation and the administration open the application without login;
   * the page contains no data (002 contracts/ui.md, tasks.md T022).
   */
  @Test
  @DisplayName("Seiten der Kontoanlage und Verwaltung öffnen die Anwendung")
  void servesPagesOfFeature002() throws Exception {
    for (String path :
        List.of(
            "/konto-anlegen",
            "/konto-anlegen/passwort",
            "/konto-anlegen/passkey",
            "/freigabe-ausstehend",
            "/verwaltung/einladungen",
            "/verwaltung/freigaben",
            "/verwaltung/konten")) {
      MvcResult result = mvc.perform(MockMvcRequestBuilders.get(path)).andReturn();
      assertThat(result.getResponse().getStatus()).as(path).isEqualTo(200);
      assertThat(result.getResponse().getForwardedUrl()).as(path).isEqualTo("/index.html");
    }
  }

  /**
   * The settings of a trusted person (023) open the application on a reload, a bookmark or the link
   * of the notice; the page contains no data.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("023: /einstellungen öffnet die Anwendung auch beim direkten Aufruf")
  void servesSettingsPage() throws Exception {
    MvcResult result = mvc.perform(MockMvcRequestBuilders.get("/einstellungen")).andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getForwardedUrl()).isEqualTo("/index.html");
  }

  /**
   * The page of the import from the old system (024) opens the application on a reload; the page
   * contains no data. Multipart is parsed only on the two import paths; elsewhere it is an
   * unsupported type (024 FR-012, 001 FR-044).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("024: /mandate/uebernahme öffnet die Anwendung; Multipart nur für den Import")
  void servesLegacyImportPage() throws Exception {
    MvcResult page = mvc.perform(MockMvcRequestBuilders.get("/mandate/uebernahme")).andReturn();
    assertThat(page.getResponse().getStatus()).isEqualTo(200);
    assertThat(page.getResponse().getForwardedUrl()).isEqualTo("/index.html");

    TrustedPerson person = loggedIn();
    MvcResult elsewhere =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.multipart("/api/mandates")
                    .file(
                        new org.springframework.mock.web.MockMultipartFile(
                            "file", "x.vera", null, new byte[] {1, 2, 3})));
    assertThat(elsewhere.getResponse().getStatus()).isEqualTo(415);
  }

  /**
   * The routes of the retention administration (004), of the export (005) and of the organisation
   * (006), of the VAT rates (008) and of the contribution (009) open the application without login,
   * also on a reload; the page contains no data.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName(
      "Seiten „Aufbewahrung“, „Export“, „Organisation“, „Umsatzsteuersätze“, „Beitragseinzug“"
          + " und „Prüfgrenzen“ öffnen die Anwendung")
  void servesPagesOfFeatures004To013() throws Exception {
    for (String path :
        List.of(
            "/verwaltung/aufbewahrung",
            "/export",
            "/verwaltung/organisation",
            "/verwaltung/steuersaetze",
            "/verwaltung/beitragseinzug",
            "/verwaltung/pruefgrenzen",
            "/verwaltung/einzelstuecke",
            "/mandate/AAAAAAAAAAAAAAAAAAAAAA/version/1",
            "/beitragseinzug")) {
      MvcResult result = mvc.perform(MockMvcRequestBuilders.get(path)).andReturn();
      assertThat(result.getResponse().getStatus()).as(path).isEqualTo(200);
      assertThat(result.getResponse().getForwardedUrl()).as(path).isEqualTo("/index.html");
    }
  }

  /**
   * The frequently asked questions (038), read and maintained, open the application on a reload or
   * a bookmark; the page itself contains no data.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("038: beide Seiten „Häufige Fragen“ öffnen die Anwendung auch beim direkten Aufruf")
  void servesFaqPages() throws Exception {
    for (String path : List.of("/haeufige-fragen", "/verwaltung/haeufige-fragen")) {
      MvcResult result = mvc.perform(MockMvcRequestBuilders.get(path)).andReturn();
      assertThat(result.getResponse().getStatus()).as(path).isEqualTo(200);
      assertThat(result.getResponse().getForwardedUrl()).as(path).isEqualTo("/index.html");
    }
  }

  /**
   * The maintenance of the annexes (041) opens the application on a reload or a bookmark.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("041: „Anlagen zum Antrag“ öffnet die Anwendung auch beim direkten Aufruf")
  void servesAnnexPage() throws Exception {
    MvcResult result = mvc.perform(MockMvcRequestBuilders.get("/verwaltung/anlagen")).andReturn();
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getForwardedUrl()).isEqualTo("/index.html");
  }

  /**
   * The notices (046) and the check page (047) of the office open the application on a reload or a
   * bookmark.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName(
      "046, 047: Liste, Meldung und Prüfseite öffnen die Anwendung auch beim direkten Aufruf")
  void servesOfficePages() throws Exception {
    for (String path :
        List.of(
            "/geschaeftsstelle",
            "/geschaeftsstelle/meldungen/AAAAAAAAAAAAAAAAAAAAAA",
            "/pruefung")) {
      MvcResult result = mvc.perform(MockMvcRequestBuilders.get(path)).andReturn();
      assertThat(result.getResponse().getStatus()).as(path).isEqualTo(200);
      assertThat(result.getResponse().getForwardedUrl()).as(path).isEqualTo("/index.html");
    }
  }

  /**
   * The pages of the proposals (048) open the application on a reload or a bookmark.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("048: Vorschläge und Auswertung öffnen die Anwendung auch beim direkten Aufruf")
  void servesProposalPages() throws Exception {
    for (String path :
        List.of(
            "/vorschlaege",
            "/geschaeftsstelle/vorschlaege",
            "/geschaeftsstelle/sonstige-positionen")) {
      MvcResult result = mvc.perform(MockMvcRequestBuilders.get(path)).andReturn();
      assertThat(result.getResponse().getStatus()).as(path).isEqualTo(200);
      assertThat(result.getResponse().getForwardedUrl()).as(path).isEqualTo("/index.html");
    }
  }

  /** The pages of the transfers (049 contracts/ui.md) open the application. */
  @Test
  @DisplayName("049: Seiten der Übergaben öffnen die Oberfläche")
  void servesTransferPages() throws Exception {
    for (String path :
        List.of(
            "/mandate/uebergaben",
            "/mandate/uebergaben/neu",
            "/geschaeftsstelle/uebergaben",
            "/verwaltung/uebergaben")) {
      MvcResult result = mvc.perform(MockMvcRequestBuilders.get(path)).andReturn();
      assertThat(result.getResponse().getStatus()).as(path).isEqualTo(200);
      assertThat(result.getResponse().getForwardedUrl()).as(path).isEqualTo("/index.html");
    }
  }

  /** The pages of the questions to the office (050 contracts/ui.md) open the application. */
  @Test
  @DisplayName("050: Seiten der Fragen an die Geschäftsstelle öffnen die Oberfläche")
  void servesQuestionPages() throws Exception {
    for (String path :
        List.of(
            "/fragen",
            "/fragen/neu",
            "/fragen/AAAAAAAAAAAAAAAAAAAAAA",
            "/geschaeftsstelle/fragen",
            "/geschaeftsstelle/fragen/AAAAAAAAAAAAAAAAAAAAAA")) {
      MvcResult result = mvc.perform(MockMvcRequestBuilders.get(path)).andReturn();
      assertThat(result.getResponse().getStatus()).as(path).isEqualTo(200);
      assertThat(result.getResponse().getForwardedUrl()).as(path).isEqualTo("/index.html");
    }
  }

  /** TRACE is rejected and echoes nothing, not even the session cookie. */
  @Test
  @DisplayName("TRACE wird abgewiesen")
  void rejectsTrace() throws Exception {
    TrustedPerson person = loggedIn();
    MvcResult result =
        person.browser().send(MockMvcRequestBuilders.request(HttpMethod.TRACE, "/api/mandates"));
    assertThat(result.getResponse().getStatus()).isBetween(400, 499);
    assertThat(body(result)).doesNotContain("VERA_SESSION").doesNotContain("TRACE /api");
  }

  /** A foreign origin gets no CORS permission, neither in a preflight nor in a request. */
  @Test
  @DisplayName("kein CORS für fremde Ursprünge")
  void noCrossOriginSharing() throws Exception {
    TrustedPerson person = loggedIn();
    MvcResult request =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.post("/api/mandates/list")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}")
                    .header("Origin", "https://angreifer.example"));
    MvcResult preflight =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.options("/api/mandates")
                    .header("Origin", "https://angreifer.example")
                    .header("Access-Control-Request-Method", "POST"));
    for (MvcResult result : List.of(request, preflight)) {
      assertThat(result.getResponse().getHeader("Access-Control-Allow-Origin")).isNull();
      assertThat(result.getResponse().getHeader("Access-Control-Allow-Credentials")).isNull();
    }
  }
}
