package de.vera.next.identity.internal.webauthn;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.audit.SecurityFactor;
import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.AccountStatus;
import de.vera.next.identity.internal.SecurityEvents;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.web.webauthn.api.AuthenticatorTransport;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.CredentialRecord;
import org.springframework.security.web.webauthn.api.ImmutableCredentialRecord;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCose;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialDescriptor;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialType;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Registered passkeys in MongoDB collection {@code passkeys} (data-model.md: passkeys, research
 * R5).
 *
 * <p>Stores public key, signature counter, label, transports, backup flags and the attestation of
 * the registration, which the verification needs; no secrets and no biometrics. A newly registered
 * passkey is recorded as {@code PASSKEY_ADDED}; if that is not possible, the registration fails
 * (FR-037). The label is limited to 100 characters.
 */
@Component
public class PasskeyStore implements UserCredentialRepository {

  /** Collection of the passkeys. */
  static final String COLLECTION = "passkeys";

  /** Longest label (data-model.md: passkeys.label). */
  private static final int MAX_LABEL = 100;

  private final MongoTemplate mongo;
  private final AccountRepository accounts;
  private final SecurityEvents events;

  /**
   * Creates the store.
   *
   * @param mongo database access
   * @param accounts the accounts
   * @param events security events
   */
  PasskeyStore(MongoTemplate mongo, AccountRepository accounts, SecurityEvents events) {
    this.mongo = mongo;
    this.accounts = accounts;
    this.events = events;
  }

  /**
   * Tells whether an account has at least one passkey.
   *
   * @param userHandle the WebAuthn user handle of the account
   * @return true if a passkey is registered
   */
  public boolean hasPasskey(byte[] userHandle) {
    return mongo.exists(Query.query(where("userHandle").is(new Binary(userHandle))), COLLECTION);
  }

  /**
   * Removes a passkey.
   *
   * @param credentialId the credential ID
   */
  @Override
  public void delete(Bytes credentialId) {
    mongo.remove(Query.query(where("_id").is(credentialId.toBase64UrlString())), COLLECTION);
  }

  /**
   * Stores a new passkey or updates counter and last use of a known one.
   *
   * @param record the credential record
   */
  @Override
  public void save(CredentialRecord record) {
    String id = record.getCredentialId().toBase64UrlString();
    boolean isNew = !mongo.exists(Query.query(where("_id").is(id)), COLLECTION);
    String label = record.getLabel();
    if (label.length() > MAX_LABEL) {
      throw new IllegalArgumentException("Passkey label longer than " + MAX_LABEL);
    }
    if (isNew) {
      Account account = accounts.findByWebAuthnUserHandle(record.getUserEntityUserId().getBytes());
      HttpServletRequest request = currentRequest();
      if (account == null || request == null) {
        throw new IllegalStateException(
            "A passkey can only be registered for an account in a request");
      }
      events.require(
          SecurityEventType.PASSKEY_ADDED, account.id(), SecurityFactor.PASSKEY, request);
    }
    Document document = document(id, record);
    if (isNew) {
      Account account = accounts.findByWebAuthnUserHandle(record.getUserEntityUserId().getBytes());
      if (account != null
          && account.status() == AccountStatus.REGISTERING
          && account.registrationExpiresAt() != null) {
        // A passkey of a running account creation ends with it (002 data-model.md:
        // passkeys.pendingUntil).
        document.append("pendingUntil", Date.from(account.registrationExpiresAt()));
      } else if (account != null
          && account.status() == AccountStatus.RESET_PENDING
          && account.reset() != null) {
        // A passkey of a running reset counts only after its completion and ends with the reset
        // (003 data-model.md: passkeys.pendingUntil, research R6).
        document.append("pendingUntil", Date.from(account.reset().expiresAt()));
      }
    }
    mongo.save(document, COLLECTION);
  }

  /**
   * Finds a passkey by credential ID.
   *
   * @param credentialId the credential ID
   * @return the record, or null
   */
  @Override
  public @Nullable CredentialRecord findByCredentialId(Bytes credentialId) {
    Document document =
        mongo.findById(credentialId.toBase64UrlString(), Document.class, COLLECTION);
    // A passkey of a running account creation or reset is never valid for a login (003
    // data-model.md: passkeys).
    return document == null || document.containsKey("pendingUntil") ? null : record(document);
  }

  /**
   * Lists the passkeys of an account.
   *
   * @param userId the WebAuthn user handle
   * @return the records
   */
  @Override
  public List<CredentialRecord> findByUserId(Bytes userId) {
    return mongo
        .find(
            Query.query(where("userHandle").is(new Binary(userId.getBytes()))),
            Document.class,
            COLLECTION)
        .stream()
        .map(PasskeyStore::record)
        .toList();
  }

  /**
   * Lists the passkeys of a running account creation or reset as excluded credentials (003 research
   * R6): during a reset the old passkeys are replaced, so an authenticator that still holds one
   * must not be refused.
   *
   * @param userHandle the WebAuthn user handle
   * @return the descriptors of the provisional passkeys
   */
  public List<PublicKeyCredentialDescriptor> pendingDescriptors(byte[] userHandle) {
    return mongo
        .find(
            Query.query(
                where("userHandle").is(new Binary(userHandle)).and("pendingUntil").exists(true)),
            Document.class,
            COLLECTION)
        .stream()
        .map(PasskeyStore::record)
        .map(record ->
            PublicKeyCredentialDescriptor.builder()
                .id(record.getCredentialId())
                .transports(record.getTransports())
                .build())
        .toList();
  }

  /**
   * Converts a record for storage.
   *
   * @param id the credential ID as text
   * @param record the record
   * @return the document
   */
  private static Document document(String id, CredentialRecord record) {
    return new Document("_id", id)
        .append("userHandle", new Binary(record.getUserEntityUserId().getBytes()))
        .append("publicKey", new Binary(record.getPublicKey().getBytes()))
        .append("signatureCount", record.getSignatureCount())
        .append("uvInitialized", record.isUvInitialized())
        .append(
            "transports",
            record.getTransports().stream().map(AuthenticatorTransport::getValue).toList())
        .append("backupEligible", record.isBackupEligible())
        .append("backupState", record.isBackupState())
        .append("label", record.getLabel())
        .append("createdAt", Date.from(record.getCreated()))
        .append("lastUsedAt", Date.from(record.getLastUsed()))
        .append("attestationObject", binary(record.getAttestationObject()))
        .append("attestationClientDataJSON", binary(record.getAttestationClientDataJSON()));
  }

  /**
   * Converts optional bytes for storage.
   *
   * @param bytes the bytes, possibly absent
   * @return the binary, or null
   */
  private static @Nullable Binary binary(@Nullable Bytes bytes) {
    return bytes == null ? null : new Binary(bytes.getBytes());
  }

  /**
   * Reads optional bytes.
   *
   * @param document the stored document
   * @param field the field name
   * @return the bytes, or null
   */
  private static @Nullable Bytes bytes(Document document, String field) {
    Binary binary = document.get(field, Binary.class);
    return binary == null ? null : new Bytes(binary.getData());
  }

  /**
   * Converts a stored document.
   *
   * @param document the document
   * @return the record
   */
  private static CredentialRecord record(Document document) {
    Set<AuthenticatorTransport> transports =
        document.getList("transports", String.class).stream()
            .map(AuthenticatorTransport::valueOf)
            .collect(Collectors.toSet());
    return ImmutableCredentialRecord.builder()
        .credentialType(PublicKeyCredentialType.PUBLIC_KEY)
        .credentialId(Bytes.fromBase64(document.getString("_id")))
        .userEntityUserId(new Bytes(document.get("userHandle", Binary.class).getData()))
        .publicKey(new ImmutablePublicKeyCose(document.get("publicKey", Binary.class).getData()))
        .signatureCount(document.get("signatureCount", Number.class).longValue())
        .uvInitialized(document.getBoolean("uvInitialized"))
        .transports(transports)
        .backupEligible(document.getBoolean("backupEligible"))
        .backupState(document.getBoolean("backupState"))
        .label(document.getString("label"))
        .created(document.getDate("createdAt").toInstant())
        .lastUsed(document.getDate("lastUsedAt").toInstant())
        .attestationObject(bytes(document, "attestationObject"))
        .attestationClientDataJSON(bytes(document, "attestationClientDataJSON"))
        .build();
  }

  /**
   * Returns the request handled by the current thread.
   *
   * @return the request, or null outside a request
   */
  private static @Nullable HttpServletRequest currentRequest() {
    return RequestContextHolder.getRequestAttributes()
            instanceof ServletRequestAttributes attributes
        ? attributes.getRequest()
        : null;
  }
}
