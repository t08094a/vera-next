package de.vera.next.mandate.internal.draft;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.vera.next.audit.SecurityEventLog;
import de.vera.next.mandate.internal.DraftMandates;
import de.vera.next.mandate.internal.DraftMandates.MandateFacts;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Edge cases of saving drafts that the API can hardly reach (code review 025). */
class DraftServiceTest {

  private static final String MANDATE = "MMMMMMMMMMMMMMMMMMMMMM";

  private final DraftStore store = mock(DraftStore.class);
  private final DraftProtection protection = mock(DraftProtection.class);
  private final DraftMandates mandates = mock(DraftMandates.class);
  private final UserId account = new UserId(UUID.randomUUID());
  private final DraftService service =
      new DraftService(
          store,
          protection,
          mandates,
          mock(UsageLimiter.class),
          mock(SecurityEventLog.class),
          Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC));

  /** A draft over 32 KB is refused like other values, so the event is throttled (FR-010). */
  @Test
  @DisplayName("zu großer Entwurf wird wie andere abgewiesene Werte gedrosselt")
  void tooLargeIsThrottled() {
    when(store.find(anyString(), any())).thenReturn(Optional.empty());
    when(protection.newDataKey()).thenReturn(WrappedDataKey.of(new byte[] {1}));
    when(protection.encrypt(any(), any(), anyString()))
        .thenThrow(
            new ValidationFailedException(List.of(new FieldError("values", "DRAFT_TOO_LARGE"))));

    assertThatThrownBy(() ->
            service.save(
                account,
                new DraftService.Input(
                    DraftForm.MANDATE_CREATE, null, null, null, Map.of("lastName", "x"))))
        .isInstanceOfSatisfying(
            DraftRejectedException.class,
            e -> {
              assertThat(e.form()).isEqualTo("MANDATE_CREATE");
              assertThat(e.errors()).containsExactly(new FieldError("values", "DRAFT_TOO_LARGE"));
            });
  }

  /**
   * A mandate deleted between the check and the save takes the new draft with it (FR-011): the
   * draft is removed again and the save answered as not existing.
   */
  @Test
  @DisplayName("Mandat dazwischen gelöscht: neuer Entwurf wird wieder entfernt")
  void mandateGoneMeanwhile() {
    MandateFacts facts = new MandateFacts(MANDATE, 30001, 0, false, "Erika", Map.of());
    when(mandates.own(eq(account), eq(MANDATE), any()))
        .thenReturn(Optional.of(facts))
        .thenReturn(Optional.empty());
    when(store.find(anyString(), any())).thenReturn(Optional.empty());
    when(protection.newDataKey()).thenReturn(WrappedDataKey.of(new byte[] {1}));
    when(protection.encrypt(any(), any(), anyString())).thenReturn(new byte[] {2});

    assertThatThrownBy(() ->
            service.save(
                account,
                new DraftService.Input(
                    DraftForm.MANDATE_EDIT, MANDATE, null, 0L, Map.of("lastName", "x"))))
        .isInstanceOf(ResourceNotAccessibleException.class);
    verify(store).removeOwn(eq(account.value().toString()), anyString());
  }
}
