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

  /** The commands of 002: setup code and roles of administrators (FR-023, FR-026). */
  @Test
  @DisplayName("versteht setup-code und admin grant|revoke")
  void parsesCommandsOf002() {
    assertThat(MaintenanceCommand.parse(List.of("setup-code")).kind())
        .isEqualTo(MaintenanceCommand.Kind.SETUP_CODE);
    assertThat(MaintenanceCommand.parse(List.of("admin", "grant", "--user", "vp-a")))
        .isEqualTo(new MaintenanceCommand(MaintenanceCommand.Kind.ADMIN_GRANT, "vp-a"));
    assertThat(MaintenanceCommand.parse(List.of("admin", "revoke", "--user", "vp-a")))
        .isEqualTo(new MaintenanceCommand(MaintenanceCommand.Kind.ADMIN_REVOKE, "vp-a"));
  }

  /** The command lock of 003 with note and optional confirmation (003 FR-014, research R12). */
  @Test
  @DisplayName("versteht lock mit Vermerk und optionaler Bestätigung")
  void parsesLock() {
    assertThat(MaintenanceCommand.parse(List.of("lock", "--user", "vp-a", "--note", "Verdacht")))
        .isEqualTo(new MaintenanceCommand(MaintenanceCommand.Kind.LOCK, "vp-a", "Verdacht", false));
    assertThat(
            MaintenanceCommand.parse(
                List.of(
                    "lock",
                    "--user",
                    "admin-a",
                    "--note",
                    "letzter Administrator",
                    "--confirm-last-administrator")))
        .isEqualTo(
            new MaintenanceCommand(
                MaintenanceCommand.Kind.LOCK, "admin-a", "letzter Administrator", true));
    assertThat(
            new MaintenanceCommand(MaintenanceCommand.Kind.LOCK, "vp-a", "Verdacht", true)
                .properties())
        .containsEntry(MaintenanceCommand.NOTE, "Verdacht")
        .containsEntry(MaintenanceCommand.CONFIRM, "true");
  }

  /** {@code reset-code --user NAME} creates a reset code as the operator (003 FR-014). */
  @Test
  @DisplayName("liest reset-code mit Benutzerkennung")
  void parsesResetCode() {
    assertThat(MaintenanceCommand.parse(List.of("reset-code", "--user", "vp-a")))
        .isEqualTo(new MaintenanceCommand(MaintenanceCommand.Kind.RESET_CODE, "vp-a"));
  }

  /** {@code unlock --user NAME} ends the lock of one account (003 FR-014). */
  @Test
  @DisplayName("liest unlock --user")
  void parsesUnlock() {
    assertThat(MaintenanceCommand.parse(List.of("unlock", "--user", "vp-a")))
        .isEqualTo(new MaintenanceCommand(MaintenanceCommand.Kind.UNLOCK, "vp-a"));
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
            List.of("admin", "grant"),
            List.of("admin", "create", "--user", "x"),
            List.of("setup-code", "x"),
            List.of("lock", "--user", "vp-a"),
            List.of("reset-code"),
            List.of("reset-code", "--user", " "),
            List.of("reset-code", "--user", "vp-a", "--note", "x"),
            List.of("lock", "--user", "vp-a", "--note", " "),
            List.of("lock", "--user", "vp-a", "--note", "x", "--force"),
            List.of("lock", "--note", "x", "--user", "vp-a"),
            List.of("unlock"),
            List.of("unlock", "--user", " "),
            List.of("unlock", "--user", "vp-a", "--confirm-last-administrator"),
            List.of("delete"))) {
      assertThatThrownBy(() -> MaintenanceCommand.parse(args))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Aufruf");
    }
  }

  /**
   * The maintenance tool has no command for deletion holds, approvals or the retention run: holds
   * are set only by administrators in the web application (004 tasks.md T043, US2 scenario 6).
   */
  @Test
  @DisplayName("keine Befehle für Löschsperren, Freigaben oder den Löschlauf")
  void noRetentionCommands() {
    for (List<String> args :
        List.<List<String>>of(
            List.of("hold"),
            List.of("hold", "--number", "12345"),
            List.of("deletion-hold", "--instance"),
            List.of("lift", "--hold", "INSTANCE"),
            List.of("approve"),
            List.of("retention"),
            List.of("restored"))) {
      assertThatThrownBy(() -> MaintenanceCommand.parse(args))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Aufruf");
    }
  }
}
