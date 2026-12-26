package de.vera.next.mandate.internal.draft;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.ValidationFailedException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Encryption of drafts with an own data key, bound to the draft (025 FR-015, research R2). */
class DraftProtectionTest {

  private static final String DRAFT = "CCCCCCCCCCCCCCCCCCCCCC";

  private final DataProtector protector = mock(DataProtector.class);
  private final DraftProtection protection = new DraftProtection(protector);
  private final WrappedDataKey key = WrappedDataKey.of(new byte[] {1, 2, 3});

  /** Values are encrypted with the context of collection and draft ID. */
  @Test
  @DisplayName("Werte mit dem Kontext des Entwurfs verschlüsselt")
  void boundToDraft() {
    when(protector.encrypt(any(), eq(key), any())).thenReturn(new byte[] {9});
    protection.encrypt(Map.of("lastName", "Erika"), key, DRAFT);
    verify(protector)
        .encrypt(
            eq("{\"lastName\":\"Erika\"}".getBytes(StandardCharsets.UTF_8)),
            eq(key),
            eq(new ProtectionContext("mandate_drafts", DRAFT)));
  }

  /** Decryption uses the ID of the stored draft, so a ciphertext copied elsewhere fails. */
  @Test
  @DisplayName("Entschlüsseln mit der ID des gespeicherten Entwurfs")
  void decryptWithOwnId() {
    DraftDocument draft =
        new DraftDocument(
            DRAFT,
            "account",
            DraftTarget.of(DraftForm.MANDATE_CREATE, null, null),
            null,
            DraftDocument.StoredState.OPEN,
            key,
            new byte[] {7},
            new byte[0],
            Instant.EPOCH,
            Instant.EPOCH,
            null);
    when(protector.decrypt(any(), eq(key), eq(new ProtectionContext("mandate_drafts", DRAFT))))
        .thenReturn(
            "{\"lastName\":\"Erika\",\"directDebit\":true}".getBytes(StandardCharsets.UTF_8));
    assertThat(protection.decrypt(draft))
        .containsEntry("lastName", "Erika")
        .containsEntry("directDebit", true);
  }

  /** The label has its own context, so it cannot be swapped with the values. */
  @Test
  @DisplayName("Name der Liste mit eigenem Kontext")
  void labelContext() {
    when(protector.encrypt(any(), eq(key), any())).thenReturn(new byte[] {9});
    protection.encryptLabel("Erika", key, DRAFT);
    verify(protector)
        .encrypt(any(), eq(key), eq(new ProtectionContext("mandate_drafts.label", DRAFT)));
  }

  /** More than 32 KB of values are refused before encryption (FR-010). */
  @Test
  @DisplayName("mehr als 32 KB abgewiesen")
  void tooLarge() {
    Map<String, Object> values =
        Map.of("publicNote", "x".repeat(DraftProtection.MAX_PLAINTEXT_BYTES));
    assertThatThrownBy(() -> protection.encrypt(values, key, DRAFT))
        .isInstanceOfSatisfying(
            ValidationFailedException.class,
            e -> assertThat(e.errors().getFirst().code()).isEqualTo("DRAFT_TOO_LARGE"));
  }
}
