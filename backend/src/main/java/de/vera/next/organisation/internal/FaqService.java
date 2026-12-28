package de.vera.next.organisation.internal;

import de.vera.next.shared.StateConflictException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * The frequently asked questions for trusted persons (038). Administrators maintain the list with
 * renewed login, history and security event; until the first change the shipped questions apply.
 * The texts never go into security events or logs (plan T-F6).
 */
@Service
public class FaqService {

  /** Field of the history and kind of the security event (038 data-model.md). */
  static final String FAQ = "FAQ";

  private final MongoTemplate mongo;
  private final OrganisationService organisation;
  private final List<FaqEntry> defaults;

  /**
   * Creates the service and reads the shipped questions.
   *
   * @param mongo the database
   * @param organisation renewed login, history, security event and transaction
   */
  FaqService(MongoTemplate mongo, OrganisationService organisation) {
    this.mongo = mongo;
    this.organisation = organisation;
    this.defaults = FaqDefaults.load();
  }

  /**
   * Reads the questions; without cache, so that a change applies at the next page view (FR-010).
   *
   * @return the entries with version and last change
   */
  public StoredFaq current() {
    Document document =
        mongo.findById(
            OrganisationCollections.FAQ_ID, Document.class, OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredFaq(defaults, 0L, null, null);
    }
    return new StoredFaq(
        document.getList("entries", Document.class).stream()
            .map(entry ->
                new FaqEntry(
                    entry.getString("topic"),
                    entry.getString("question"),
                    entry.getString("answer")))
            .toList(),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Replaces the questions (FR-005, FR-008, FR-009): document, history entry and security event in
   * one transaction; without a difference nothing is written.
   *
   * @param entries the checked entries in the new order
   * @param version the version the change is based on; 0 while the shipped questions apply
   * @param request the request, for the renewed login and the source address
   * @return the stored questions
   * @throws OrganisationService.ReauthenticationRequiredException without renewed login
   * @throws StateConflictException {@code STALE_VERSION} if the version is outdated
   */
  public StoredFaq change(List<FaqEntry> entries, long version, HttpServletRequest request) {
    Administrator admin = Administrator.current();
    organisation.requireReauthentication(admin, request);
    StoredFaq current = current();
    if (current.version() != version) {
      throw new StateConflictException(OrganisationService.STALE_VERSION);
    }
    if (current.entries().equals(entries)) {
      return current;
    }
    List<Document> changes = new ArrayList<>();
    OrganisationService.addChange(
        changes, FAQ, summary(current.entries(), entries), summary(entries, current.entries()));
    organisation.replaceSetting(
        OrganisationCollections.FAQ_ID,
        version,
        "entries",
        entries.stream()
            .map(entry ->
                new Document("topic", entry.topic())
                    .append("question", entry.question())
                    .append("answer", entry.answer()))
            .toList(),
        admin,
        FAQ,
        changes);
    return current();
  }

  /**
   * Describes one side of a change for the history (data-model.md): the entries that the other side
   * does not have and, if the entries on both sides changed their order, the order of all.
   *
   * @param side the entries of this side
   * @param other the entries of the other side
   * @return the description, or {@code null} if this side has nothing of its own
   */
  static @Nullable String summary(List<FaqEntry> side, List<FaqEntry> other) {
    List<String> lines =
        side.stream()
            .filter(entry -> !other.contains(entry))
            .map(FaqEntry::summary)
            .collect(Collectors.toCollection(ArrayList::new));
    List<FaqEntry> kept = side.stream().filter(other::contains).toList();
    if (!kept.equals(other.stream().filter(side::contains).toList())) {
      lines.add(
          "Reihenfolge: "
              + side.stream().map(FaqEntry::question).collect(Collectors.joining("; ")));
    }
    return lines.isEmpty() ? null : String.join("\n", lines);
  }

  /**
   * The questions with version and last change.
   *
   * @param entries the entries in the order of the administrator
   * @param version version for changes; 0 while the shipped questions apply
   * @param lastChangedAt time of the last change, or {@code null} for the shipped questions
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredFaq(
      List<FaqEntry> entries,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}
}
