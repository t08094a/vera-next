package de.vera.next.mandate.internal.draft.web;

import de.vera.next.mandate.internal.TrustedPersons;
import de.vera.next.mandate.internal.draft.DraftForm;
import de.vera.next.mandate.internal.draft.DraftService;
import de.vera.next.mandate.internal.draft.DraftService.Detail;
import de.vera.next.mandate.internal.draft.DraftService.Summary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Drafts of the mandate forms (025 contracts/api.md), only for the logged in trusted person and
 * only her own drafts.
 */
@RestController
@RequestMapping(path = "/api/drafts", produces = MediaType.APPLICATION_JSON_VALUE)
class DraftController {

  private final DraftService service;
  private final TrustedPersons trustedPersons;

  /**
   * Creates the controller.
   *
   * @param service the drafts
   * @param trustedPersons the logged in trusted person
   */
  DraftController(DraftService service, TrustedPersons trustedPersons) {
    this.service = service;
    this.trustedPersons = trustedPersons;
  }

  /**
   * Saves the draft of a form target ({@code saveDraft}).
   *
   * @param input target and values
   * @return ID and time of the save
   */
  @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  DraftService.Saved save(@Valid @RequestBody DraftInput input) {
    return service.save(
        trustedPersons.current(),
        new DraftService.Input(
            input.form(),
            input.mandateId(),
            input.objectId(),
            input.baseVersion(),
            input.values()));
  }

  /**
   * All own drafts ({@code listDrafts}).
   *
   * @return the list, newest first
   */
  @GetMapping
  DraftList list() {
    return new DraftList(service.list(trustedPersons.current()));
  }

  /**
   * Numbers of own drafts ({@code countDrafts}).
   *
   * @return the numbers
   */
  @GetMapping("/count")
  DraftService.Count count() {
    return service.count(trustedPersons.current());
  }

  /**
   * An own draft with its values ({@code getDraft}).
   *
   * @param draftId the draft
   * @return the draft
   */
  @GetMapping("/{draftId}")
  DraftResponse get(@PathVariable String draftId) {
    return DraftResponse.of(service.get(trustedPersons.current(), draftId));
  }

  /**
   * Notes that the form was saved ({@code markDraftSaved}).
   *
   * @param draftId the draft
   * @param binding created mandate and object for a new target, optional
   */
  @PostMapping(path = "/{draftId}/saved")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void saved(
      @PathVariable String draftId, @RequestBody(required = false) @Nullable DraftBinding binding) {
    service.markSaved(
        trustedPersons.current(),
        draftId,
        binding == null ? null : binding.mandateId(),
        binding == null ? null : binding.objectId());
  }

  /**
   * Removes an own draft ({@code deleteDraft}).
   *
   * @param draftId the draft
   */
  @DeleteMapping("/{draftId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void delete(@PathVariable String draftId) {
    service.delete(trustedPersons.current(), draftId);
  }

  /**
   * Body of {@code saveDraft} (contracts/api.md: DraftInput).
   *
   * @param form the form
   * @param mandateId the mandate, null at creation
   * @param objectId the object, null for a new one
   * @param baseVersion version of the mandate the input is based on
   * @param values raw values of the form
   */
  record DraftInput(
      @NotNull DraftForm form,
      @Nullable String mandateId,
      @Nullable String objectId,
      @Nullable Long baseVersion,
      @NotNull Map<String, @Nullable Object> values) {

    /**
     * Hides the values.
     *
     * @return the form only
     */
    @Override
    public String toString() {
      return "DraftInput[form=" + form + "]";
    }
  }

  /**
   * Body of {@code markDraftSaved} (contracts/api.md: DraftBinding).
   *
   * @param mandateId the created mandate or the mandate of the created object
   * @param objectId the created object
   */
  record DraftBinding(@Nullable String mandateId, @Nullable String objectId) {}

  /**
   * Answer of {@code listDrafts}.
   *
   * @param drafts the summaries
   */
  record DraftList(List<Summary> drafts) {}

  /**
   * Answer of {@code getDraft} (contracts/api.md: Draft).
   *
   * @param id the draft ID
   * @param form the form
   * @param mandateId the mandate
   * @param objectId the object
   * @param state the state
   * @param savedAt the last save
   * @param baseVersion version of the mandate the input is based on
   * @param mandateChanged whether the mandate was saved since
   * @param values the values
   */
  record DraftResponse(
      String id,
      DraftForm form,
      @Nullable String mandateId,
      @Nullable String objectId,
      DraftService.State state,
      Instant savedAt,
      @Nullable Long baseVersion,
      boolean mandateChanged,
      Map<String, Object> values) {

    /**
     * Builds the answer.
     *
     * @param detail the draft
     * @return the answer
     */
    static DraftResponse of(Detail detail) {
      Summary summary = detail.summary();
      return new DraftResponse(
          summary.id(),
          summary.form(),
          summary.mandateId(),
          summary.objectId(),
          summary.state(),
          summary.savedAt(),
          detail.baseVersion(),
          detail.mandateChanged(),
          detail.values());
    }

    /**
     * Hides the values.
     *
     * @return ID and form only
     */
    @Override
    public String toString() {
      return "DraftResponse[id=" + id + ", form=" + form + "]";
    }
  }
}
