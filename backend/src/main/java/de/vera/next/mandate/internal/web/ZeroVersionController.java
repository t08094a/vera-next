package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.ZeroVersions;
import de.vera.next.mandate.internal.web.VersionController.FloorEntry;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for setting a terminated mandate to 0,00 € (045 contracts/api.md). Only translates
 * between HTTP and {@link ZeroVersions}, which checks caller, ownership, status, version and
 * limits.
 */
@RestController
@RequestMapping(
    path = "/api/mandates/{mandateId}/zero-version",
    produces = MediaType.APPLICATION_JSON_VALUE)
class ZeroVersionController {

  private final ZeroVersions zeroVersions;
  private final MandateResponses responses;

  /**
   * Creates the controller.
   *
   * @param zeroVersions the versions of 0,00 €
   * @param responses the answers with mandate
   */
  ZeroVersionController(ZeroVersions zeroVersions, MandateResponses responses) {
    this.zeroVersions = zeroVersions;
    this.responses = responses;
  }

  /**
   * Operation {@code getZeroVersionOptions}: the possible days and the totals at the cutoffs.
   *
   * @param mandateId the public ID
   * @return what the dialog needs
   */
  @GetMapping
  OptionsResponse options(@PathVariable String mandateId) {
    ZeroVersions.Options options = zeroVersions.options(mandateId);
    return new OptionsResponse(
        options.earliest(),
        options.latest(),
        options.floors().stream().map(FloorEntry::of).toList());
  }

  /**
   * Operation {@code setMandateToZero}: closes the version of 0,00 €.
   *
   * @param mandateId the public ID
   * @param body version, confirmation and the day the insurance cover ends
   * @return the mandate after the step
   */
  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse set(@PathVariable String mandateId, @Valid @RequestBody ZeroRequest body) {
    return responses.of(zeroVersions.set(mandateId, body.version(), body.validFrom()));
  }

  /**
   * Body of {@code setMandateToZero}; the confirmation must be given explicitly.
   *
   * @param version the version the step is based on
   * @param confirmed must be {@code true}
   * @param validFrom from when there is no insurance cover, as ISO text
   */
  record ZeroRequest(
      @NotNull @Min(0) Long version,
      @NotNull @AssertTrue Boolean confirmed,
      @Nullable @Pattern(regexp = TerminationRequests.ISO_DATE) String validFrom) {}

  /**
   * Answer of {@code getZeroVersionOptions}.
   *
   * @param earliest the first possible day
   * @param latest the last possible day
   * @param floors the totals at the cutoffs, oldest first
   */
  record OptionsResponse(LocalDate earliest, LocalDate latest, List<FloorEntry> floors) {}
}
