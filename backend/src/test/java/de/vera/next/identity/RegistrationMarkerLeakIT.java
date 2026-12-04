package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.nio.charset.StandardCharsets;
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
 * Values of codes, notes, passwords and entered user names appear nowhere outside their intended
 * answer (002 tasks.md T032; FR-003, FR-021; plan T-A7; like 001 MarkerValueLeakIT).
 */
@ExtendWith(OutputCaptureExtension.class)
class RegistrationMarkerLeakIT extends RegistrationIntegrationTest {

  private static final String NOTE = "MarkerVermerk7q";

  private static final String WRONG_CODE = "MRKR-QQQQ-QQQ7";

  private static final String MARKER_PASSWORD = "MarkerPasswort7q mit genug Zeichen";

  private static final String ENTERED_USERNAME = "markerkennung7q";

  /**
   * Searches logs, events, stored codes and error answers for the markers.
   *
   * @param output captured console output
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName(
      "Codewert, Vermerk, Passwort und eingegebene Kennung nirgends in Logs und Ereignissen")
  void markersNowhere(CapturedOutput output) throws Exception {
    Administrator admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    admin.reauthenticate();
    MvcResult created =
        admin.browser().sendJson(post("/api/admin/invitations"), "{\"note\":\"" + NOTE + "\"}");
    String code = json(created).path("code").asString();
    List<String> answers = new ArrayList<>();

    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    answers.add(body(redeem(browser, WRONG_CODE)));
    answers.add(body(redeem(browser, code)));
    answers.add(body(password(browser, MARKER_PASSWORD)));
    LoginBrowser other = new LoginBrowser(mvc);
    other.login(ENTERED_USERNAME, MARKER_PASSWORD);

    List<String> markers =
        List.of(
            code,
            code.replace("-", ""),
            NOTE,
            WRONG_CODE,
            WRONG_CODE.replace("-", ""),
            MARKER_PASSWORD,
            ENTERED_USERNAME);
    List<String> events = new ArrayList<>();
    mongo.getCollection("security_events").find().forEach(event -> events.add(event.toJson()));
    String storedCodes = all("invitations");
    for (String marker : markers) {
      assertThat(output.getAll()).as("log " + marker).doesNotContain(marker);
      assertThat(String.join("\n", events)).as("events " + marker).doesNotContain(marker);
      assertThat(String.join("\n", answers)).as("answers " + marker).doesNotContain(marker);
      if (!marker.equals(NOTE)) {
        assertThat(storedCodes).as("codes " + marker).doesNotContain(marker);
      }
    }
  }

  /**
   * Reads all documents of a collection.
   *
   * @param collection the collection
   * @return their JSON
   */
  private String all(String collection) {
    List<String> documents = new ArrayList<>();
    mongo.getCollection(collection).find().forEach((Document d) -> documents.add(d.toJson()));
    return String.join("\n", documents);
  }

  /**
   * Returns the body of an answer.
   *
   * @param result the result
   * @return the body
   * @throws Exception if it cannot be read
   */
  private static String body(MvcResult result) throws Exception {
    return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
  }
}
