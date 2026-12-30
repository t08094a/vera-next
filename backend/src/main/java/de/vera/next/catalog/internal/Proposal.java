package de.vera.next.catalog.internal;

import de.vera.next.mandate.TemplateProperties;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/**
 * A position proposed as template for everybody (048 data-model.md: position_template_proposals).
 * Mandate and position never leave the module; {@link #toString()} names no values.
 *
 * @param id the random ID
 * @param properties the checked properties of a template
 * @param proposedBy the trusted person
 * @param proposedAt when it was proposed
 * @param mandateId the mandate of the position
 * @param positionId the position
 * @param status the state
 * @param decision the decision, or {@code null} while open
 */
record Proposal(
    String id,
    TemplateProperties properties,
    UserId proposedBy,
    Instant proposedAt,
    String mandateId,
    String positionId,
    ProposalStatus status,
    @Nullable Decision decision) {

  /**
   * A decision.
   *
   * @param by the Geschäftsführer or administrator
   * @param at when
   * @param templateId the template of an accepted or merged proposal, else {@code null}
   * @param reason the reason of a rejection, else {@code null}
   */
  record Decision(UserId by, Instant at, @Nullable String templateId, @Nullable String reason) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Decision[redacted]";
    }
  }

  /**
   * The document of an open proposal.
   *
   * @return the document without its end
   */
  Document toDocument() {
    Document document = new Document("_id", id);
    TemplateFields.of(properties)
        .forEach((field, value) -> {
          if (value != null) {
            document.append(field, value);
          }
        });
    return document
        .append(ProposalStore.PROPOSED_BY, proposedBy.value())
        .append(ProposalStore.PROPOSED_AT, Date.from(proposedAt))
        .append("mandateId", mandateId)
        .append("positionId", positionId)
        .append(ProposalStore.OPEN_POSITION, positionId)
        .append(ProposalStore.STATUS, status.name());
  }

  /**
   * Reads a proposal.
   *
   * @param document the document
   * @return the proposal
   */
  static Proposal from(Document document) {
    UUID decidedBy = document.get(ProposalStore.DECIDED_BY, UUID.class);
    return new Proposal(
        document.getString("_id"),
        TemplateFields.from(document),
        new UserId(document.get(ProposalStore.PROPOSED_BY, UUID.class)),
        document.getDate(ProposalStore.PROPOSED_AT).toInstant(),
        document.getString("mandateId"),
        document.getString("positionId"),
        ProposalStatus.valueOf(document.getString(ProposalStore.STATUS)),
        decidedBy == null
            ? null
            : new Decision(
                new UserId(decidedBy),
                Objects.requireNonNull(document.getDate(ProposalStore.DECIDED_AT)).toInstant(),
                document.getString(ProposalStore.TEMPLATE_ID),
                document.getString(ProposalStore.REASON)));
  }

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "Proposal[redacted]";
  }
}
