package de.vera.next.maintenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of the command line of the maintenance tool (tasks.md T110). */
class MaintenanceCommandTest {

  /** The three commands are understood. */
  @Test
  @DisplayName("versteht die drei Befehle")
  void parses() {
    assertThat(MaintenanceCommand.parse(List.of("sessions", "--user", "vp.a")))
        .isEqualTo(new MaintenanceCommand(MaintenanceCommand.Kind.SESSIONS_OF_USER, "vp.a"));
    assertThat(MaintenanceCommand.parse(List.of("sessions", "--all")).kind())
        .isEqualTo(MaintenanceCommand.Kind.ALL_SESSIONS);
    assertThat(MaintenanceCommand.parse(List.of("reencrypt")).kind())
        .isEqualTo(MaintenanceCommand.Kind.REENCRYPT);
  }

  /** Anything else is refused with the usage text. */
  @Test
  @DisplayName("weist Unbekanntes mit Aufrufhinweis ab")
  void refusesOthers() {
    for (List<String> args :
        List.<List<String>>of(
            List.of(),
            List.of("sessions"),
            List.of("sessions", "--user", " "),
            List.of("delete"))) {
      assertThatThrownBy(() -> MaintenanceCommand.parse(args))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Aufruf");
    }
  }
}
