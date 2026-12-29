package de.vera.next.mandate.internal.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import de.vera.next.mandate.internal.ContributionFloors;
import de.vera.next.mandate.internal.ContributionFloors.Floor;
import de.vera.next.mandate.internal.LiftedVersion;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.MandateDepreciation;
import de.vera.next.mandate.internal.MandateVersion;
import de.vera.next.mandate.internal.MandateVersions;
import de.vera.next.mandate.internal.MandateVersions.ClosedVersion;
import de.vera.next.mandate.internal.StoredContent;
import de.vera.next.mandate.internal.VersionHistory;
import de.vera.next.mandate.internal.VersionKind;
import de.vera.next.shared.ResourceNotAccessibleException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the versions of the insurance certificate (020 contracts/api.md). Only translates
 * between HTTP and {@link MandateVersions}; the services check caller, ownership, status, version
 * and limits.
 */
@RestController
@Validated
@RequestMapping(path = "/api/mandates/{mandateId}", produces = MediaType.APPLICATION_JSON_VALUE)
class VersionController {

  /** Largest version number accepted in a path. */
  private static final int MAX_NUMBER = 100_000;

  /** Form of a calendar day; the service checks whether the day exists. */
  private static final String ISO_DATE = "[0-9]{4}-[0-9]{2}-[0-9]{2}";

  private final MandateVersions versions;
  private final MandateResponses responses;
  private final MandateDepreciation depreciation;
  private final ContributionFloors floors;

  /**
   * Creates the controller.
   *
   * @param versions the versions
   * @param responses the answers with mandate
   * @param depreciation the depreciation plans of single items, for the state of a version
   * @param floors the totals at the cutoffs for reductions (027)
   */
  VersionController(
      MandateVersions versions,
      MandateResponses responses,
      MandateDepreciation depreciation,
      ContributionFloors floors) {
    this.versions = versions;
    this.responses = responses;
    this.depreciation = depreciation;
    this.floors = floors;
  }

  /**
   * Operation {@code openVersion}: „Versicherungsschein aktualisieren“ (US1).
   *
   * @param mandateId the mandate
   * @param body the version of the mandate
   * @return the mandate with the open version
   */
  @PostMapping(path = "/versions", consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse open(@PathVariable String mandateId, @Valid @RequestBody VersionRequest body) {
    return responses.of(versions.open(mandateId, body.version()));
  }

  /**
   * Operation {@code closeVersion} (US1, FR-005).
   *
   * @param mandateId the mandate
   * @param body the version of the mandate, for version 1 the handover of the documents, from
   *     version 2 the valid-from date
   * @return the mandate after closing
   */
  @PostMapping(path = "/versions/open/close", consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse close(@PathVariable String mandateId, @Valid @RequestBody CloseRequest body) {
    return responses.of(
        versions.close(mandateId, body.version(), body.validFrom(), body.documentsHandedOverOn()));
  }

  /**
   * Operation {@code discardVersion} (FR-017).
   *
   * @param mandateId the mandate
   * @param body the version of the mandate
   * @return the mandate after discarding
   */
  @PostMapping(path = "/versions/open/discard", consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse discard(@PathVariable String mandateId, @Valid @RequestBody VersionRequest body) {
    return responses.of(versions.discard(mandateId, body.version()));
  }

  /**
   * Operation {@code resetVersionItem} (US4, FR-010).
   *
   * @param mandateId the mandate
   * @param body the version of the mandate, kind and ID of the element
   * @return the mandate after the reset
   */
  @PostMapping(path = "/versions/open/reset", consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse reset(@PathVariable String mandateId, @Valid @RequestBody ResetRequest body) {
    return responses.of(versions.reset(mandateId, body.version(), body.kind(), body.itemId()));
  }

  /**
   * Operation {@code getContributionFloors}: the totals at the cutoffs for reductions, for the hint
   * in the dialog that closes a version (027 FR-013 to FR-015).
   *
   * @param mandateId the mandate
   * @return one entry per fiscal year the valid-from date may fall into
   */
  @GetMapping("/versions/open/contribution-floors")
  FloorsResponse contributionFloors(@PathVariable String mandateId) {
    return new FloorsResponse(floors.of(mandateId).stream().map(FloorEntry::of).toList());
  }

  /**
   * Operation {@code listVersions}: the closed versions with summary (US3, US5).
   *
   * @param mandateId the mandate
   * @return the versions, oldest first
   */
  @GetMapping("/versions")
  VersionList list(@PathVariable String mandateId) {
    return new VersionList(versions.list(mandateId).stream().map(VersionEntry::of).toList());
  }

  /**
   * Operation {@code getVersion}: the state of a closed version with the master data at closing
   * (FR-004, FR-012).
   *
   * @param mandateId the mandate
   * @param number the number
   * @return the version
   */
  @GetMapping("/versions/{number}")
  VersionState get(
      @PathVariable String mandateId, @PathVariable @Min(1) @Max(MAX_NUMBER) int number) {
    ClosedVersion closed =
        versions.get(mandateId, number).orElseThrow(ResourceNotAccessibleException::new);
    StoredContent snapshot = closed.snapshot();
    if (snapshot == null) {
      throw new ResourceNotAccessibleException();
    }
    MandateContent content = snapshot.content();
    boolean net = Boolean.TRUE.equals(content.vatDeductible());
    return new VersionState(
        closed.mandateNumber(),
        VersionEntry.of(closed),
        MandateResponse.input(content),
        PositionResponse.of(content.positions(), net),
        PositionGroupResponse.of(content.groups()),
        BuildingResponse.of(content.buildings()),
        depreciation.of(content).map(DepreciationResponse::of).orElse(null));
  }

  /**
   * Operation {@code getVersionDocument}: the PDF stored at closing (021 FR-013 to FR-015, FR-019).
   *
   * @param mandateId the mandate
   * @param number the number
   * @return the PDF as attachment, never cached
   */
  @GetMapping(path = "/versions/{number}/document", produces = MediaType.APPLICATION_PDF_VALUE)
  ResponseEntity<byte[]> document(
      @PathVariable String mandateId, @PathVariable @Min(1) @Max(MAX_NUMBER) int number) {
    MandateVersions.StoredPdf stored =
        versions.document(mandateId, number).orElseThrow(ResourceNotAccessibleException::new);
    String name =
        "Versicherungsschein-" + stored.mandateNumber() + "-V" + stored.versionNumber() + ".pdf";
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(name).build().toString())
        .cacheControl(CacheControl.noStore())
        .body(stored.pdf());
  }

  /**
   * Operation {@code getVersionHistory}: the history of every position, group, room and building
   * (US3, FR-008).
   *
   * @param mandateId the mandate
   * @return the history
   */
  @GetMapping("/history")
  HistoryResponse history(@PathVariable String mandateId) {
    return new HistoryResponse(versions.history(mandateId));
  }

  /**
   * Body with the version of the mandate.
   *
   * @param version the version the step is based on
   */
  record VersionRequest(@NotNull @Min(0) Long version) {}

  /**
   * Body of {@code closeVersion}.
   *
   * @param version the version the step is based on
   * @param validFrom the valid-from date as ISO text, from version 2
   * @param documentsHandedOverOn the handover of policy and statutes as ISO text, version 1 only
   *     (033 FR-006)
   */
  record CloseRequest(
      @NotNull @Min(0) Long version,
      @Nullable @Pattern(regexp = ISO_DATE) String validFrom,
      @Nullable @Pattern(regexp = ISO_DATE) String documentsHandedOverOn) {}

  /**
   * Body of {@code resetVersionItem}.
   *
   * @param version the version the step is based on
   * @param kind {@code POSITION}, {@code GROUP} or {@code BUILDING}
   * @param itemId the ID of the element
   */
  record ResetRequest(
      @NotNull @Min(0) Long version,
      @Nullable @Pattern(regexp = "POSITION|GROUP|BUILDING") String kind,
      @Nullable @Size(max = 64) String itemId) {}

  /**
   * The totals at the cutoffs.
   *
   * @param floors one entry per fiscal year with a cutoff, oldest first
   */
  record FloorsResponse(List<FloorEntry> floors) {}

  /**
   * The total at the cutoff of one fiscal year (027 contracts/api.md).
   *
   * @param fiscalYear name of the year
   * @param start first day of the year
   * @param end last day of the year
   * @param reductionCutoff the cutoff
   * @param sumAtCutoff the total there, or {@code null} if no version applies
   */
  record FloorEntry(
      String fiscalYear,
      LocalDate start,
      LocalDate end,
      LocalDate reductionCutoff,
      @Nullable String sumAtCutoff) {

    /**
     * Converts an entry.
     *
     * @param floor the total at the cutoff
     * @return the entry
     */
    static FloorEntry of(Floor floor) {
      BigDecimal sum = floor.sumAtCutoff();
      return new FloorEntry(
          floor.year().fiscalYear(),
          floor.year().start(),
          floor.year().end(),
          floor.year().date(),
          sum == null ? null : MandateContent.plain(sum));
    }

    /**
     * Hides the total.
     *
     * @return the fiscal year only
     */
    @Override
    public String toString() {
      return "FloorEntry[" + fiscalYear + "]";
    }
  }

  /**
   * The closed versions.
   *
   * @param items the versions, oldest first
   */
  record VersionList(List<VersionEntry> items) {}

  /**
   * A closed version (contracts/api.md: VersionListEntry).
   *
   * @param number the number
   * @param status {@code LIFTED} if it no longer counts (045 FR-014), else {@code CLOSED}
   * @param liftedAt when it was lifted, if so
   * @param liftedReason why it was lifted, if so
   * @param startedAt when it was opened
   * @param closedAt when it was closed
   * @param validFrom from when it applies
   * @param kind the derived kind
   * @param totalSumNew the total of this version
   * @param totalSumPrevious the total of the previous version
   * @param summary the summary
   */
  record VersionEntry(
      int number,
      String status,
      @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable Instant liftedAt,
      @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable String liftedReason,
      Instant startedAt,
      Instant closedAt,
      LocalDate validFrom,
      String kind,
      String totalSumNew,
      String totalSumPrevious,
      VersionSummaryResponse summary) {

    /**
     * Converts a closed version.
     *
     * @param closed the version with summary
     * @return the entry
     */
    static VersionEntry of(ClosedVersion closed) {
      MandateVersion version = closed.version();
      LiftedVersion lifted = closed.lifted();
      return new VersionEntry(
          version.number(),
          lifted == null ? "CLOSED" : "LIFTED",
          lifted == null ? null : lifted.liftedAt(),
          lifted == null ? null : lifted.reason().name(),
          version.startedAt(),
          version.closedAt(),
          version.validFrom(),
          // Totals and kind from the encrypted summary, bound to mandate and number (FR-021).
          VersionKind.of(
                  version.number(),
                  closed.summary().totals().before(),
                  closed.summary().totals().after())
              .name(),
          MandateContent.plain(closed.summary().totals().after()),
          MandateContent.plain(closed.summary().totals().before()),
          VersionSummaryResponse.of(closed.summary()));
    }
  }

  /**
   * The state of a closed version (contracts/api.md: MandateVersion).
   *
   * @param mandateNumber the mandate number, for the heading of the preview (032 FR-004)
   * @param version the version with summary
   * @param content certificate and master data at closing
   * @param positions the positions
   * @param positionGroups the groups and rooms
   * @param buildings the buildings
   * @param depreciation the depreciation plans of single items, if any
   */
  record VersionState(
      int mandateNumber,
      VersionEntry version,
      MandateInput content,
      List<PositionResponse> positions,
      List<PositionGroupResponse> positionGroups,
      List<BuildingResponse> buildings,
      @Nullable DepreciationResponse depreciation) {}

  /**
   * The history.
   *
   * @param items one entry per position, group, room and building
   */
  record HistoryResponse(List<VersionHistory.Item> items) {}
}
