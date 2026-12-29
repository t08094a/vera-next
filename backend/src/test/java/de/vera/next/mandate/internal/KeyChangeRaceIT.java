package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.protection.WrappedDataKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * A change read before a key maintenance must not restore the old data key (FR-046; code review of
 * 2026-12-01).
 *
 * <p>The key maintenance keeps the version, because the content does not change. A change that read
 * the mandate before the maintenance and writes after it therefore matches the version; the update
 * must still fail, otherwise the old data key returns and the change log entries re-encrypted with
 * the new key can no longer be decrypted.
 */
class KeyChangeRaceIT extends MandateIntegrationTest {

  @Autowired private MandateRepository mandates;
  @Autowired private ContentProtection protection;

  /** The stale write is rejected, the new data key stays. */
  @Test
  @DisplayName("Änderung mit altem Datenschlüssel nach Neuverschlüsselung wird abgewiesen")
  void staleKeyIsRejected() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    MandateDocument stale = mandates.findOwn(a.id(), id).orElseThrow();

    WrappedDataKey key = protection.newDataKey();
    byte[] content = protection.encryptRaw(protection.decryptRaw(stale), key, id);
    assertThat(mandates.replaceKey(stale, key, content)).isTrue();

    MandateDocument next =
        new MandateDocument(
            stale.id(),
            stale.mandateNumber(),
            stale.ownerId(),
            stale.status(),
            stale.documentsHandedOverOn(),
            stale.termination(),
            stale.pastTerminations(),
            stale.dataKey(),
            stale.version() + 1,
            stale.creationRequestId(),
            stale.createdAt(),
            stale.updatedAt(),
            stale.content(),
            stale.openVersion(),
            stale.sumsReviewedOn(),
            stale.liftedVersions());

    assertThat(mandates.replaceIfCurrent(next, stale.version())).isFalse();
    assertThat(mandates.findOwn(a.id(), id).orElseThrow().dataKey()).isEqualTo(key);
  }
}
