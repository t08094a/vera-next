package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * Lifting a hold in the web application (tasks.md T041; spec 004 FR-011, US2 scenarios 3 and 8;
 * research R10). The removal by the retention run is checked by {@code HoldLiftRunIT}, which needs
 * the context of the retention process.
 */
class HoldLiftIT extends RetentionWebTest {

  /**
   * The lifting is requested after a renewed login, takes effect at the earliest after 7 days and
   * shows in the overview; a second request is refused.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Aufheben: erneute Anmeldung, frühestens nach 7 Tagen, in der Übersicht sichtbar")
  void requestLift() throws Exception {
    admin.reauthenticate();
    set(admin.browser(), mandateHold(12345));
    clock.advance(Duration.ofMinutes(10));

    MvcResult withoutRenewal = lift(admin.browser(), "M-12345");
    assertThat(withoutRenewal.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(withoutRenewal).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(rejections("HOLD_LIFT", "REAUTHENTICATION_REQUIRED")).isEqualTo(1);

    admin.reauthenticate();
    long guardBefore = guard();
    MvcResult lifted = lift(admin.browser(), "M-12345");

    assertThat(lifted.getResponse().getStatus()).isEqualTo(200);
    JsonNode hold = json(lifted);
    Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
    assertThat(hold.path("liftRequestedBy").asString()).isEqualTo(admin.username());
    assertThat(Instant.parse(hold.path("liftRequestedAt").asString())).isEqualTo(now);
    assertThat(Instant.parse(hold.path("liftEffectiveAt").asString()))
        .isEqualTo(now.plus(Duration.ofDays(7)));
    assertThat(overview().path("holds").get(0).path("liftEffectiveAt").asString())
        .isEqualTo(hold.path("liftEffectiveAt").asString());
    assertThat(find("deletion_holds", "M-12345")).containsKey("liftRequestedBy");
    assertThat(guard()).isEqualTo(guardBefore + 1);
    assertThat(
            count(
                "security_events",
                new Document("type", "DELETION_HOLD_LIFT_REQUESTED")
                    .append("details.scope", "MANDATE")
                    .append("details.mandateNumber", "12345")))
        .isEqualTo(1);

    MvcResult again = lift(admin.browser(), "M-12345");
    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(again).path("code").asString()).isEqualTo("LIFT_ALREADY_REQUESTED");
    assertThat(rejections("HOLD_LIFT", "LIFT_ALREADY_REQUESTED")).isEqualTo(1);
  }

  /**
   * Another administrator revokes the lifting; the hold stays without it (US2 scenario 8).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Rücknahme durch einen anderen Administrator: Sperre wirkt ohne Aufhebung weiter")
  void revokeByAnotherAdministrator() throws Exception {
    admin.reauthenticate();
    set(admin.browser(), instanceHold());
    lift(admin.browser(), "INSTANCE");
    Administrator other = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));

    MvcResult withoutRenewal = revoke(other.browser(), "INSTANCE");
    assertThat(withoutRenewal.getResponse().getStatus()).isEqualTo(403);
    assertThat(rejections("HOLD_LIFT_REVOKE", "REAUTHENTICATION_REQUIRED")).isEqualTo(1);

    other.reauthenticate();
    MvcResult revoked = revoke(other.browser(), "INSTANCE");

    assertThat(revoked.getResponse().getStatus()).isEqualTo(200);
    JsonNode hold = json(revoked);
    assertThat(hold.has("liftRequestedBy")).isFalse();
    assertThat(hold.has("liftEffectiveAt")).isFalse();
    assertThat(hold.path("setBy").asString()).isEqualTo(admin.username());
    assertThat(find("deletion_holds", "INSTANCE"))
        .doesNotContainKeys("liftRequestedBy", "liftRequestedByName", "liftRequestedAt")
        .doesNotContainKey("liftEffectiveAt");
    assertThat(
            count(
                "security_events",
                new Document("type", "DELETION_HOLD_LIFT_REVOKED")
                    .append("details.scope", "INSTANCE")))
        .isEqualTo(1);

    MvcResult again = revoke(other.browser(), "INSTANCE");
    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(again).path("code").asString()).isEqualTo("NO_LIFT_REQUESTED");
  }

  /**
   * Unknown and malformed holds are not found, before and after the renewed login.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("unbekannte oder ungültige Sperre: 404")
  void unknownHold() throws Exception {
    admin.reauthenticate();

    for (String id : new String[] {"M-12345", "M-1234", "m-12345", "INSTANCE2", "X"}) {
      assertThat(lift(admin.browser(), id).getResponse().getStatus()).as(id).isEqualTo(404);
      assertThat(revoke(admin.browser(), id).getResponse().getStatus()).as(id).isEqualTo(404);
    }
    assertThat(count("deletion_holds", new Document())).isZero();
  }
}
