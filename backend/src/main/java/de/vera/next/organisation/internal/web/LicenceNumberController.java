package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.internal.LicenceNumberService;
import de.vera.next.organisation.internal.LicenceNumberService.StoredLicence;
import de.vera.next.organisation.internal.LicenceNumberValidation;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The licence number of the association (043 contracts/api.md). The filter chain of {@code
 * identity} lets only administrators with both factors below {@code /api/admin} (plan T-S1).
 */
@RestController
@RequestMapping("/api/admin/organisation/licence")
class LicenceNumberController {

  private final LicenceNumberService service;

  /**
   * Creates the controller.
   *
   * @param service the licence number
   */
  LicenceNumberController(LicenceNumberService service) {
    this.service = service;
  }

  /**
   * The input of a change.
   *
   * @param number the number; {@code null} or empty removes it
   * @param version the version read before, 0 without
   */
  record LicenceNumberInput(@Nullable String number, @Nullable Long version) {}

  /**
   * Operation {@code getLicenceNumber}.
   *
   * @return the number with version and last change
   */
  @GetMapping
  Map<String, @Nullable Object> read() {
    return view(service.current());
  }

  /**
   * Operation {@code changeLicenceNumber}, with renewed login.
   *
   * @param input number and version
   * @param request the request, for the renewed login
   * @return the stored number
   */
  @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, @Nullable Object> change(
      @RequestBody LicenceNumberInput input, HttpServletRequest request) {
    String number = LicenceNumberValidation.forChange(input.number(), input.version());
    return view(service.change(number, Objects.requireNonNull(input.version()), request));
  }

  /**
   * The stored number as in the contract.
   *
   * @param stored the stored number
   * @return the fields; without last change before the first one
   */
  private static Map<String, @Nullable Object> view(StoredLicence stored) {
    Map<String, @Nullable Object> view = new LinkedHashMap<>();
    view.put("number", stored.number());
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }
}
