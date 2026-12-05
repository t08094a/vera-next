package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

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
 * Code values, new passwords and entered user names of a reset appear in no log, event, stored code
 * or error answer (003 tasks.md T038, FR-010, FR-016, plan T-K10).
 */
@ExtendWith(OutputCaptureExtension.class)
class ResetMarkerLeakIT extends ResetIntegrationTest {

  private static final String WRONG_CODE = "MRKR-QQQQ-QQQ7";

  private static final String MARKER_PASSWORD = "MarkerRuecksetzPasswort7q mit genug Zeichen";

  private static final String ENTERED_USERNAME = "markerruecksetz7q";

  /**
   * Searches logs, events, stored codes and answers for the markers.
   *
   * @param output captured console output
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Codewert, neues Passwort und eingegebene Kennung nirgends")
  void markersNowhere(CapturedOutput output) throws Exception {
    Person person = person();
    admin.reauthenticate();
    MvcResult created = createCode(person.id());
    String code = json(created).path("code").asString();
    List<String> answers = new ArrayList<>();

    LoginBrowser browser = new LoginBrowser(mvc);
    answers.add(body(redeemReset(browser, ENTERED_USERNAME, code)));
    answers.add(body(redeemReset(browser, person.username(), WRONG_CODE)));
    LoginBrowser running = new LoginBrowser(mvc);
    answers.add(
        body(
            redeemReset(
                running,
                person.username(),
                code.toLowerCase(java.util.Locale.ROOT).replace("-", ""))));
    answers.add(body(resetPassword(running, MARKER_PASSWORD + " " + person.username())));
    answers.add(body(resetPassword(running, MARKER_PASSWORD)));
    running.registerPasskey(new SoftwarePasskey(LoginBrowser.ORIGIN));
    running.createRecoveryCodes();
    running.acknowledgeRecoveryCodes();

    List<String> markers =
        List.of(
            code,
            code.replace("-", ""),
            code.toLowerCase(java.util.Locale.ROOT).replace("-", ""),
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
      assertThat(storedCodes).as("codes " + marker).doesNotContain(marker);
    }
    assertThat(account(person.username()).getString("status")).isEqualTo("ACTIVE");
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
