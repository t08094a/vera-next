package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.LogoImage;
import de.vera.next.organisation.internal.Administrator;
import de.vera.next.organisation.internal.LogoService;
import de.vera.next.organisation.internal.LogoUsage;
import de.vera.next.organisation.internal.OrganisationStore;
import de.vera.next.organisation.internal.OrganisationStore.StoredLogo;
import de.vera.next.organisation.internal.OrganisationStore.StoredLogoSettings;
import de.vera.next.shared.ResourceNotAccessibleException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Min;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

/**
 * Logos of the organisation for administrators (022 contracts/api.md). The filter chain lets only
 * administrators with both factors through ({@code /api/admin/**}); {@link Administrator} checks
 * the role once more. Files come as raw body of type {@code image/png} or {@code image/svg+xml},
 * never as {@code multipart}; the type is recognized by content in {@link LogoService}.
 */
@RestController
@Validated
@RequestMapping("/api/admin/organisation")
class LogoController {

  /** Accepted content types of an upload. */
  private static final String SVG = "image/svg+xml";

  private final LogoService logos;
  private final OrganisationStore store;

  /**
   * Creates the controller.
   *
   * @param logos check, storage and removal
   * @param store reading the logos
   */
  LogoController(LogoService logos, OrganisationStore store) {
    this.logos = logos;
    this.store = store;
  }

  /**
   * Both logos without image and the maximum size (AdminLogos).
   *
   * @return 200 with the logos
   */
  @GetMapping("/logos")
  Map<String, Object> list() {
    Administrator.current();
    return view();
  }

  /**
   * The stored logo as image, only for administrators (022 FR-001).
   *
   * @param usage program or certificate
   * @param request the request, for the revalidation
   * @return 200 with the image, 304, or 404 without logo
   */
  @GetMapping("/logos/{usage}")
  ResponseEntity<byte[]> image(@PathVariable String usage, WebRequest request) {
    Administrator.current();
    LogoUsage found = usageOf(usage);
    String checksum = store.logoChecksum(found).orElseThrow(ResourceNotAccessibleException::new);
    ResponseEntity<byte[]> unchanged = LogoImages.notModified(checksum, request);
    if (unchanged != null) {
      return unchanged;
    }
    LogoImage logo = store.logo(found).image();
    if (logo == null) {
      throw new ResourceNotAccessibleException();
    }
    return LogoImages.answer(logo);
  }

  /**
   * Checks a selected file without storing it (022 FR-001).
   *
   * @param usage program or certificate
   * @param upload the raw file
   * @return 200 with type, size and size in bytes (LogoCheck)
   */
  @PostMapping(
      path = "/logos/{usage}/check",
      consumes = {MediaType.IMAGE_PNG_VALUE, SVG},
      produces = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> check(@PathVariable String usage, @RequestBody byte[] upload) {
    LogoImage logo = logos.check(usageOf(usage), upload);
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("type", logo.type().name());
    view.put("width", logo.width());
    view.put("height", logo.height());
    view.put("bytes", logo.content().length);
    return view;
  }

  /**
   * Checks and stores a logo (022 FR-001).
   *
   * @param usage program or certificate
   * @param version the version read before
   * @param upload the raw file
   * @param request the request
   * @return 200 with the logos
   */
  @PutMapping(
      path = "/logos/{usage}",
      consumes = {MediaType.IMAGE_PNG_VALUE, SVG},
      produces = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> save(
      @PathVariable String usage,
      @RequestParam @Min(0) long version,
      @RequestBody byte[] upload,
      HttpServletRequest request) {
    logos.save(usageOf(usage), upload, version, request);
    return view();
  }

  /**
   * Removes a logo (022 FR-001).
   *
   * @param usage program or certificate
   * @param version the version read before
   * @param request the request
   * @return 200 with the logos
   */
  @DeleteMapping(path = "/logos/{usage}", produces = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> remove(
      @PathVariable String usage, @RequestParam @Min(0) long version, HttpServletRequest request) {
    logos.remove(usageOf(usage), version, request);
    return view();
  }

  /**
   * Changes the maximum size (022 FR-008).
   *
   * @param input maximum size and version read before
   * @param request the request
   * @return 200 with the logos
   */
  @PutMapping(
      path = "/logo-settings",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> changeSettings(
      @RequestBody LogoSettingsInput input, HttpServletRequest request) {
    long maxBytes = LogoService.validMaxBytes(input.maxBytes(), input.version());
    logos.changeSettings(maxBytes, java.util.Objects.requireNonNull(input.version()), request);
    return view();
  }

  /**
   * The answer with both logos and the maximum size.
   *
   * @return the view
   */
  private Map<String, Object> view() {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("program", logoView(store.logo(LogoUsage.PROGRAM)));
    view.put("certificate", logoView(store.logo(LogoUsage.CERTIFICATE)));
    StoredLogoSettings settings = store.logoSettings();
    Map<String, Object> settingsView = new LinkedHashMap<>();
    settingsView.put("maxBytes", settings.maxBytes());
    settingsView.put("version", settings.version());
    if (settings.lastChangedAt() != null) {
      settingsView.put("lastChangedAt", settings.lastChangedAt().toInstant().toString());
      settingsView.put("lastChangedBy", settings.lastChangedByName());
    }
    view.put("settings", settingsView);
    return view;
  }

  /**
   * The view of one logo.
   *
   * @param stored the stored logo
   * @return the view
   */
  private static Map<String, Object> logoView(StoredLogo stored) {
    return LogoImages.view(
        stored.image(), stored.version(), stored.lastChangedAt(), stored.lastChangedByName());
  }

  /**
   * The usage of an address part; anything but program and certificate is not present.
   *
   * @param usage the address part
   * @return the usage
   */
  private static LogoUsage usageOf(String usage) {
    return LogoUsage.ofPath(usage).orElseThrow(ResourceNotAccessibleException::new);
  }

  /**
   * Input of the maximum size (LogoSettingsChange).
   *
   * @param maxBytes the maximum size in bytes
   * @param version the version read before
   */
  record LogoSettingsInput(@Nullable Long maxBytes, @Nullable Long version) {}
}
