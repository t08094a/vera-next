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
    "/mandate/{id}",
    "/mandate/{id}/bearbeiten",
    "/konto"
  })
  String route() {
    return "forward:/index.html";
  }
}
