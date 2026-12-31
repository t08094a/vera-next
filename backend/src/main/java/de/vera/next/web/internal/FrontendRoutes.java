package de.vera.next.web.internal;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the single page application for its routes (contracts/ui.md: Routen), so that links and
 * reloads of deep routes open the application. The page itself contains no data.
 */
@Controller
class FrontendRoutes {

  /**
   * Forwards a route of the frontend to its entry page.
   *
   * @return the forward to {@code index.html}
   */
  @GetMapping({
    "/anmelden",
    "/anmelden/zweiter-faktor",
    "/erstanmeldung/passwort",
    "/erstanmeldung/passkey",
    "/mandate",
    "/mandate/neu",
    "/mandate/uebernahme",
    "/mandate/ueberpruefung",
    "/mandate/uebergaben",
    "/mandate/uebergaben/neu",
    "/mandate/{id}",
    "/mandate/{id}/bearbeiten",
    "/mandate/{id}/wechsel",
    "/mandate/{id}/version/{number}",
    "/konto",
    "/einstellungen",
    "/entwuerfe",
    "/vorschlaege",
    "/haeufige-fragen",
    "/fragen",
    "/fragen/neu",
    "/fragen/{id}",
    "/konto-anlegen",
    "/konto-anlegen/passwort",
    "/konto-anlegen/passkey",
    "/freigabe-ausstehend",
    "/verwaltung/organisation",
    "/verwaltung/einladungen",
    "/verwaltung/freigaben",
    "/verwaltung/konten",
    "/verwaltung/aufbewahrung",
    "/verwaltung/steuersaetze",
    "/verwaltung/pruefgrenzen",
    "/verwaltung/einzelstuecke",
    "/verwaltung/positionsvorlagen",
    "/verwaltung/aushaendigung",
    "/verwaltung/ueberpruefung",
    "/verwaltung/sonderkuendigung",
    "/verwaltung/haeufige-fragen",
    "/verwaltung/anlagen",
    "/verwaltung/beitragseinzug",
    "/verwaltung/uebergaben",
    "/export",
    "/beitragseinzug",
    "/geschaeftsstelle",
    "/geschaeftsstelle/meldungen/{id}",
    "/pruefung",
    "/geschaeftsstelle/vorschlaege",
    "/geschaeftsstelle/sonstige-positionen",
    "/geschaeftsstelle/uebergaben",
    "/geschaeftsstelle/fragen",
    "/geschaeftsstelle/fragen/{id}",
    "/zugang-zuruecksetzen",
    "/zugang-zuruecksetzen/passwort",
    "/zugang-zuruecksetzen/passkey"
  })
  String route() {
    return "forward:/index.html";
  }
}
