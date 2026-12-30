package de.vera.next.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Date;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

/** End of the assignments with their mandate (048 FR-026, T-S12). */
class AssignmentCleanupIT extends ProposalIntegrationTest {

  private static final String STORED = "position_assignments";

  @Autowired private ApplicationContext context;

  /** Only assignments of reduced, deleted and vanished mandates go. */
  @Test
  @DisplayName("Zuordnungen gekürzter und gelöschter Mandate enden, die übrigen bleiben")
  void removesEndedOnes() throws Exception {
    TrustedPerson person = loggedIn();
    String running = createMandate(person);
    String archived = createMandate(person);
    storeDirectly(archived, new Document("status", "ARCHIVED"));
    String reduced = createMandate(person);
    storeDirectly(
        reduced,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("reducedAt", Date.from(clock.instant()))));
    String deleted = createMandate(person);
    storeDirectly(deleted, new Document("status", "DELETED"));
    for (String mandate : new String[] {running, archived, reduced, deleted, "verschwunden"}) {
      mongo.insert(
          new Document("_id", "p-" + mandate)
              .append("mandateId", mandate)
              .append("templateId", "Pflug_AAAAAAAAAAAAAAAA")
              .append("assignedAt", Date.from(clock.instant())),
          STORED);
    }

    ReflectionTestUtils.invokeMethod(context.getBean("assignmentCleanup"), "nightly");

    assertThat(
            mongo.findDistinct(
                new org.springframework.data.mongodb.core.query.Query(),
                "mandateId",
                STORED,
                String.class))
        .containsExactlyInAnyOrder(running, archived);
    ReflectionTestUtils.invokeMethod(context.getBean("assignmentCleanup"), "nightly");
    assertThat(count(STORED, new Document())).isEqualTo(2);
  }
}
