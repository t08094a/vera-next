package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.invitation.Invitation;
import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import de.vera.next.identity.internal.invitation.InvitationStatus;
import de.vera.next.shared.UserId;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Storage of invitation and setup codes (002 tasks.md T020, data-model.md: invitations,
 * invitation_counter).
 */
class InvitationRepositoryIT extends IdentityIntegrationTest {

  @Autowired private InvitationRepository invitations;

  private final UserId admin = UserId.random();

  /** Times after the real date, so the TTL monitor of MongoDB removes nothing during the test. */
  @BeforeEach
  void future() {
    clock.setBerlinTime(LocalDateTime.of(2030, 1, 1, 10, 0));
  }

  /** A stored code is found only by its hash while it is open and not expired. */
  @Test
  @DisplayName("offener Code wird über den HMAC gefunden, abgelaufener nicht")
  void findsOpenCodeByHash() {
    Invitation created = create(hash(1));

    assertThat(invitations.findValid(hash(1), now())).contains(created);
    assertThat(invitations.findValid(hash(2), now())).isEmpty();
    assertThat(invitations.findValid(hash(1), created.expiresAt())).isEmpty();
    Document stored = mongo.getCollection("invitations").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.keySet()).doesNotContain("code");
  }

  /** Only open codes can be revoked; the note is removed, the end is kept for 2 years. */
  @Test
  @DisplayName("nur offene Codes widerrufbar, Vermerk entfernt, Aufbewahrung 2 Jahre")
  void revokesOnlyOpenCodes() {
    Invitation created = create(hash(1));

    assertThat(invitations.revoke(created.id(), admin, now())).isTrue();
    assertThat(invitations.revoke(created.id(), admin, now())).isFalse();

    Document stored = mongo.getCollection("invitations").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.getString("status")).isEqualTo("REVOKED");
    assertThat(stored.containsKey("note")).isFalse();
    assertThat(stored.getDate("retainUntil").toInstant())
        .isEqualTo(now().plus(730, ChronoUnit.DAYS));
    assertThat(invitations.findValid(hash(1), now())).isEmpty();
  }

  /** A code is used at most once. */
  @Test
  @DisplayName("ein Code wird höchstens einmal verwendet")
  void usesCodeOnce() {
    Invitation created = create(hash(1));
    UserId account = UserId.random();

    assertThat(invitations.markUsed(created.id(), account, now())).isTrue();
    assertThat(invitations.markUsed(created.id(), UserId.random(), now())).isFalse();
    assertThat(invitations.findById(created.id()).orElseThrow().status())
        .isEqualTo(InvitationStatus.USED);
  }

  /** At most 20 open invitation codes, also when created concurrently (research R10). */
  @Test
  @DisplayName("höchstens 20 offene Einladungscodes, auch bei gleichzeitiger Erzeugung")
  void limitsOpenCodes() throws Exception {
    for (int i = 0; i < 18; i++) {
      create(hash(i));
    }
    ExecutorService executor = Executors.newFixedThreadPool(4);
    List<Callable<Boolean>> tasks = new ArrayList<>();
    for (int i = 100; i < 104; i++) {
      int seed = i;
      tasks.add(() -> {
        try {
          return invitations.createIfFewerThan(invitation(), hash(seed), 20);
        } catch (RuntimeException conflict) {
          return false;
        }
      });
    }
    List<Future<Boolean>> results = executor.invokeAll(tasks);
    executor.shutdown();

    long open = mongo.getCollection("invitations").countDocuments(new Document("status", "OPEN"));
    assertThat(open).isLessThanOrEqualTo(20);
    long created = 0;
    for (Future<Boolean> result : results) {
      created += Boolean.TRUE.equals(result.get()) ? 1 : 0;
    }
    assertThat(18 + created).isEqualTo(open);
    for (int seed = 300; open < 20; seed++, open++) {
      assertThat(invitations.createIfFewerThan(invitation(), hash(seed), 20)).isTrue();
    }
    assertThat(invitations.createIfFewerThan(invitation(), hash(200), 20)).isFalse();
  }

  /** Expired codes are marked by the job; the note is removed. */
  @Test
  @DisplayName("abgelaufene Codes werden als EXPIRED gekennzeichnet")
  void expiresDueCodes() {
    Invitation created = create(hash(1));

    List<UUID> expired = invitations.expireDue(created.expiresAt());

    assertThat(expired).containsExactly(created.id());
    assertThat(invitations.findById(created.id()).orElseThrow().status())
        .isEqualTo(InvitationStatus.EXPIRED);
    assertThat(invitations.expireDue(created.expiresAt())).isEmpty();
  }

  /**
   * Creates an open invitation code.
   *
   * @param hash its hash
   * @return the stored code
   */
  private Invitation create(byte[] hash) {
    Invitation invitation = invitation();
    assertThat(invitations.createIfFewerThan(invitation, hash, 20)).isTrue();
    return invitation;
  }

  /**
   * A new invitation code of the test administrator.
   *
   * @return the code, not stored
   */
  private Invitation invitation() {
    return Invitation.open(
        UUID.randomUUID(),
        InvitationKind.INVITATION,
        "Bezirk Nord",
        admin,
        now(),
        now().plus(Duration.ofDays(7)));
  }

  /**
   * A distinct hash for a seed.
   *
   * @param seed the seed
   * @return 32 bytes
   */
  private static byte[] hash(int seed) {
    byte[] hash = new byte[32];
    hash[0] = (byte) seed;
    hash[1] = (byte) (seed >> 8);
    return hash;
  }

  /**
   * The current time of the test clock.
   *
   * @return the time
   */
  private Instant now() {
    return clock.instant();
  }
}
