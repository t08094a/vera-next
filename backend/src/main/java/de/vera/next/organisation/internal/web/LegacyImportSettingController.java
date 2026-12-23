package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.internal.Administrator;
import de.vera.next.organisation.internal.LegacyImportSettingService;
import de.vera.next.organisation.internal.OrganisationStore.StoredLegacyImport;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The switch of the import from the old system for administrators (024 FR-001, contracts/api.md).
 * Of the key the answer only says whether one is configured.
 */
@RestController
@RequestMapping(
    path = "/api/admin/organisation/legacy-import",
    produces = MediaType.APPLICATION_JSON_VALUE)
class LegacyImportSettingController {

  private final LegacyImportSettingService service;

  /**
   * Creates the controller.
   *
   * @param service the switch
   */
  LegacyImportSettingController(LegacyImportSettingService service) {
    this.service = service;
  }

  /**
   * Reads the switch.
   *
   * @return state, key configured, version and last change
   */
  @GetMapping
  Map<String, Object> read() {
    Administrator.current();
    return view(service.current());
  }

  /**
   * Switches the import on or off, with renewed login.
   *
   * @param input the new state and the version read before
   * @param request the request, for the renewed login
   * @return the stored switch
   */
  @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> change(@RequestBody SwitchInput input, HttpServletRequest request) {
    List<FieldError> errors = new ArrayList<>();
    if (input.enabled() == null) {
      errors.add(new FieldError("enabled", "REQUIRED"));
    }
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "RANGE"));
    }
    if (!errors.isEmpty() || version == null || input.enabled() == null) {
      throw new ValidationFailedException(errors);
    }
    return view(service.change(input.enabled(), version, request));
  }

  /**
   * The answer of the switch; of the key only whether it is configured.
   *
   * @param stored the stored switch
   * @return the view
   */
  private Map<String, Object> view(StoredLegacyImport stored) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("enabled", stored.enabled());
    view.put("keyConfigured", service.keyConfigured());
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }

  /**
   * Input of the switch (LegacyImportSettingChange).
   *
   * @param enabled the new state
   * @param version the version read before
   */
  record SwitchInput(@Nullable Boolean enabled, @Nullable Long version) {}
}
