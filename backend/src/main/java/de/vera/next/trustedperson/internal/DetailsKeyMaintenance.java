package de.vera.next.trustedperson.internal;

import de.vera.next.audit.ChangeLogMaintenance;
import de.vera.next.protection.DataProtectionException;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.trustedperson.TrustedPersonKeyMaintenance;
import de.vera.next.trustedperson.internal.TrustedPersonDetailsStore.Stored;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Implementation of {@link TrustedPersonKeyMaintenance} (023 FR-011, research R3), like the key
 * maintenance of the mandates: per account in one transaction decrypt the details with the old data
 * key, encrypt them with a new one and check the result for equality, re-encrypt the values of the
 * change log of the account, and store the new key only if the version is unchanged; the version
 * then goes up. An account changed concurrently or with unreadable details is skipped and counted,
 * so the run can be repeated and never stops halfway.
 */
@Component
class DetailsKeyMaintenance implements TrustedPersonKeyMaintenance {

  private static final Logger LOG = LoggerFactory.getLogger(DetailsKeyMaintenance.class);

  private final TrustedPersonDetailsStore store;
  private final ChangeLogMaintenance changeLog;
  private final TransactionTemplate transactions;

  /**
   * Creates the component.
   *
   * @param store the stored details
   * @param changeLog re-encryption of the change log
   * @param transactionManager the MongoDB transaction manager
   */
  DetailsKeyMaintenance(
      TrustedPersonDetailsStore store,
      ChangeLogMaintenance changeLog,
      PlatformTransactionManager transactionManager) {
    this.store = store;
    this.changeLog = changeLog;
    this.transactions = new TransactionTemplate(transactionManager);
  }

  @Override
  public Report reencryptAll() {
    int reencrypted = 0;
    int skipped = 0;
    for (Stored stored : store.all()) {
      boolean done;
      try {
        done = reencrypt(stored);
      } catch (DataAccessException | TransactionException | DataProtectionException failure) {
        // A concurrent change or unreadable details stop only this account; repeat the run.
        LOG.warn(
            "trusted_person_details_key_skipped account={} cause={}",
            stored.id(),
            failure.getClass().getSimpleName());
        done = false;
      }
      if (done) {
        reencrypted++;
      } else {
        skipped++;
      }
    }
    LOG.info("trusted_person_details_reencrypted count={} skipped={}", reencrypted, skipped);
    return new Report(reencrypted, skipped);
  }

  /**
   * Re-encrypts the details and change log values of one account.
   *
   * @param stored the stored document
   * @return whether the new key was stored; {@code false} if the account changed concurrently
   */
  private boolean reencrypt(Stored stored) {
    TrustedPersonDetails details = store.decrypt(stored);
    WrappedDataKey key = store.newDataKey();
    byte[] content = store.encrypt(stored.id(), details, key);
    Stored check =
        new Stored(
            stored.id(), stored.version(), stored.complete(), key, content, stored.updatedAt());
    if (!store.decrypt(check).equals(details)) {
      throw new IllegalStateException("Details differ after re-encryption");
    }
    Boolean replaced =
        transactions.execute(status -> {
          if (!store.replaceKey(stored, key, content)) {
            status.setRollbackOnly();
            return false;
          }
          changeLog.reencryptValues(stored.id(), stored.dataKey(), key);
          return true;
        });
    return Boolean.TRUE.equals(replaced);
  }
}
