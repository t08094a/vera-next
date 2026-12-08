package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.retention.internal.RetentionCommand;
import de.vera.next.retention.internal.RetentionCommand.Kind;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Command line of the retention process (tasks.md T018, 004 contracts/modules.md). */
class RetentionApplicationTest {

  /** Versteht run, status und restored. */
  @Test
  @DisplayName("versteht run, status und restored")
  void parses() {
    assertThat(RetentionCommand.parse(List.of("run")).kind()).isEqualTo(Kind.RUN);
    assertThat(RetentionCommand.parse(List.of("status")).kind()).isEqualTo(Kind.STATUS);
    assertThat(RetentionCommand.parse(List.of("restored")).kind()).isEqualTo(Kind.RESTORED);
    assertThat(RetentionCommand.parse(List.of("run")).properties())
        .containsEntry(RetentionCommand.COMMAND, "RUN")
        .containsEntry(RetentionCommand.PROCESS, "true");
  }

  /**
   * Andere Aufrufe werden mit dem Aufruftext abgewiesen; kein Befehl für Sperren oder Freigaben.
   */
  @Test
  @DisplayName(
      "andere Aufrufe werden mit dem Aufruftext abgewiesen; kein Befehl für Sperren oder Freigaben")
  void refusesOtherCalls() {
    for (List<String> args :
        List.of(
            List.<String>of(),
            List.of("run", "--force"),
            List.of("approve"),
            List.of("hold"),
            List.of("lift"))) {
      assertThatThrownBy(() -> RetentionCommand.parse(args))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage(RetentionCommand.USAGE);
    }
  }
}
