package de.vera.next.banking.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

/** Loading of the country table refuses inconsistent rules (007 research R1, data-model). */
class CountryRuleTableTest {

  /**
   * Parses a table given as text.
   *
   * @param json the table
   * @return the table
   */
  private static CountryRuleTable parse(String json) {
    return CountryRuleTable.read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
  }

  /** A consistent table loads. */
  @Test
  @DisplayName("stimmige Tabelle wird geladen")
  void loads() {
    CountryRuleTable table =
        parse(
            "{\"countries\":[{\"country\":\"DE\",\"length\":22,"
                + "\"bban\":[{\"kind\":\"n\",\"length\":18}]}]}");

    assertThat(table.rule("DE")).isPresent();
  }

  /**
   * Inconsistent tables stop the start.
   *
   * @param json the broken table
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "{\"countries\":[{\"country\":\"DE\",\"length\":21,\"bban\":[{\"kind\":\"n\",\"length\":18}]}]}",
        "{\"countries\":[{\"country\":\"DE\",\"length\":22,\"bban\":[{\"kind\":\"x\",\"length\":18}]}]}",
        "{\"countries\":[{\"country\":\"de\",\"length\":22,\"bban\":[{\"kind\":\"n\",\"length\":18}]}]}",
        "{\"countries\":[{\"country\":\"DE\",\"length\":40,\"bban\":[{\"kind\":\"n\",\"length\":36}]}]}",
        "{\"countries\":[{\"country\":\"DE\",\"length\":22,\"bban\":[{\"kind\":\"n\",\"length\":18}]},"
            + "{\"country\":\"DE\",\"length\":22,\"bban\":[{\"kind\":\"n\",\"length\":18}]}]}",
        "{\"countries\":[]}",
        "{}",
        "not json"
      })
  @DisplayName("widersprüchliche Tabelle verhindert den Start")
  void refusesInconsistentTables(String json) {
    assertThatThrownBy(() -> parse(json)).isInstanceOf(IllegalStateException.class);
  }
}
