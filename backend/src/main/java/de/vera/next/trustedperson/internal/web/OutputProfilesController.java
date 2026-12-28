package de.vera.next.trustedperson.internal.web;

import de.vera.next.trustedperson.internal.OutputProfilesInput;
import de.vera.next.trustedperson.internal.OutputProfilesService;
import de.vera.next.trustedperson.internal.OutputProfilesView;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The own profiles for printing and PDF (036 contracts/api.md): read and change. No endpoint takes
 * an account; the service always uses the logged in one (FR-030).
 */
@RestController
@RequestMapping(
    path = "/api/trusted-person/output-profiles",
    produces = MediaType.APPLICATION_JSON_VALUE)
class OutputProfilesController {

  private final OutputProfilesService service;

  /**
   * Creates the controller.
   *
   * @param service the profiles
   */
  OutputProfilesController(OutputProfilesService service) {
    this.service = service;
  }

  /**
   * Operation {@code getOutputProfiles}.
   *
   * @return the given and own profiles
   */
  @GetMapping
  OutputProfilesView profiles() {
    return service.profiles();
  }

  /**
   * Operation {@code changeOutputProfiles}.
   *
   * @param input the profiles with the version read before
   * @return the stored profiles
   */
  @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  OutputProfilesView change(@RequestBody OutputProfilesInput input) {
    return service.change(input);
  }
}
