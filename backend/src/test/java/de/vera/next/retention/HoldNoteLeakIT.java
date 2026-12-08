package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The note of a hold appears only in the list of the administrators: never in security events,
 * technical logs, error answers or headers (tasks.md T067; spec 004 SC-004; plan T-L10). The
 * retention process is checked by {@code RetentionMarkerLeakIT}; the mandate endpoints by {@code
 * MarkerValueLeakIT}.
 */
@ExtendWith(OutputCaptureExtension.class)
class HoldNoteLeakIT extends RetentionWebTest {

  /** Marker in the note; letters and digits only, so it is a valid note. */
  private static final String MARKER = "VermerkMarker7q";

  /**
   * Sets, rejects, lifts and revokes holds with the marker and searches everything outside the
   * list.
   *
   * @param output the captured technical log of the test
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Vermerk in keinem Ereignis, Log, Fehler oder Header")
  void noteNowhere(CapturedOutput output) throws Exception {
    List<String> outside = new ArrayList<>();
    MvcResult withoutRenewal = set(admin.browser(), mandateHold(12345).put("note", MARKER));
    outside.add(answer(withoutRenewal));
    admin.reauthenticate();

    MvcResult created = set(admin.browser(), mandateHold(12345).put("note", MARKER));
    assertThat(created.getResponse().getStatus()).isEqualTo(201);
    outside.add(headers(created));
    MvcResult duplicate = set(admin.browser(), mandateHold(12345).put("note", MARKER));
    assertThat(duplicate.getResponse().getStatus()).isEqualTo(409);
    outside.add(answer(duplicate));
    MvcResult invalid = set(admin.browser(), mandateHold(12346).put("note", MARKER + "<>"));
    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    outside.add(answer(invalid));
    MvcResult tooLong = set(admin.browser(), mandateHold(12347).put("note", MARKER.repeat(20)));
    outside.add(answer(tooLong));
    outside.add(headers(lift(admin.browser(), "M-12345")));
    outside.add(headers(revoke(admin.browser(), "M-12345")));
    assertThat(overview().toString()).as("die Liste zeigt den Vermerk").contains(MARKER);

    try (var client = de.vera.next.support.MongoTestSupport.openAdministratorClient()) {
      for (Document event :
          client
              .getDatabase(de.vera.next.support.MongoTestSupport.DATABASE)
              .getCollection("security_events")
              .find()) {
        outside.add(event.toJson());
      }
    }
    outside.add(output.getAll());

    assertThat(String.join("\n", outside)).doesNotContain(MARKER).doesNotContain("Marker7q");
  }

  /**
   * Body and headers of an answer.
   *
   * @param result the result
   * @return the text
   * @throws Exception if the body cannot be read
   */
  private static String answer(MvcResult result) throws Exception {
    return result.getResponse().getContentAsString() + headers(result);
  }

  /**
   * Text of all headers of an answer.
   *
   * @param result the result
   * @return the headers
   */
  private static String headers(MvcResult result) {
    StringBuilder text = new StringBuilder();
    for (String name : result.getResponse().getHeaderNames()) {
      text.append(name).append(": ").append(result.getResponse().getHeaders(name)).append('\n');
    }
    return text.toString();
  }
}
