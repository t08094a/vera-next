package de.vera.next.maintenance;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * A command of the maintenance tool, read from the command line.
 *
 * <pre>
 *   sessions --user NAME   end every session of one account (FR-055)
 *   sessions --all         end every session of every account (FR-055)
 *   reencrypt              re-encrypt all mandates and change log values (FR-046)
 *   setup-code             setup code for the first administrator (002 FR-026)
 *   admin grant --user NAME   give the role of an administrator (002 FR-023, emergency path)
 *   admin revoke --user NAME  take the role of an administrator (002 FR-023, emergency path)
 *   lock --user NAME --note TEXT [--confirm-last-administrator]
 *                          lock an account (003 FR-014, research R12)
 *   reset-code --user NAME reset code for an account (003 FR-014, research R12)
 *   unlock --user NAME     end the lock of an account (003 FR-014)
 * </pre>
 *
 * @param kind the command
 * @param user the user name, only for the commands with {@code --user}
 * @param note the note, only for {@code lock}
 * @param confirmLastAdministrator whether {@code lock} may lock the last capable administrator
 */
public record MaintenanceCommand(
    Kind kind, @Nullable String user, @Nullable String note, boolean confirmLastAdministrator) {

  /** Property carrying the command into the application context. */
  static final String COMMAND = "vera.maintenance.command";

  /** Property carrying the user name into the application context. */
  static final String USER = "vera.maintenance.user";

  /** Property carrying the note into the application context. */
  static final String NOTE = "vera.maintenance.note";

  /** Property carrying the confirmation for the last administrator into the application context. */
  static final String CONFIRM = "vera.maintenance.confirm-last-administrator";

  /** Flag confirming the lock of the last capable administrator. */
  private static final String CONFIRM_FLAG = "--confirm-last-administrator";

  /** Number of arguments of {@code lock --user NAME --note TEXT}. */
  private static final int LOCK_ARGS = 5;

  /** Position of the note in {@code lock --user NAME --note TEXT}. */
  private static final int LOCK_NOTE = 4;

  /** Number of arguments of {@code sessions --user NAME}. */
  private static final int SESSIONS_OF_USER_ARGS = 3;

  /** Number of arguments of {@code admin grant|revoke --user NAME}. */
  private static final int ADMIN_ARGS = 4;

  /** Position of the user name in {@code admin grant|revoke --user NAME}. */
  private static final int ADMIN_USER = 3;

  /** Usage text. */
  static final String USAGE =
      "Aufruf: sessions --user BENUTZERKENNUNG | sessions --all | reencrypt | setup-code"
          + " | admin grant --user BENUTZERKENNUNG | admin revoke --user BENUTZERKENNUNG"
          + " | lock --user BENUTZERKENNUNG --note VERMERK [--confirm-last-administrator]"
          + " | reset-code --user BENUTZERKENNUNG | unlock --user BENUTZERKENNUNG";

  /** Kinds of commands. */
  public enum Kind {
    /** End the sessions of one account. */
    SESSIONS_OF_USER,
    /** End the sessions of every account. */
    ALL_SESSIONS,
    /** Re-encrypt all mandates. */
    REENCRYPT,
    /** Create a setup code for the first administrator. */
    SETUP_CODE,
    /** Give the role of an administrator. */
    ADMIN_GRANT,
    /** Take the role of an administrator. */
    ADMIN_REVOKE,
    /** Lock an account. */
    LOCK,
    /** Create a reset code for an account. */
    RESET_CODE,
    /** End the lock of an account. */
    UNLOCK
  }

  /**
   * Creates a command without note.
   *
   * @param kind the command
   * @param user the user name, only for the commands with {@code --user}
   */
  public MaintenanceCommand(Kind kind, @Nullable String user) {
    this(kind, user, null, false);
  }

  /**
   * Reads the command line.
   *
   * @param args the arguments
   * @return the command
   * @throws IllegalArgumentException with the usage text if the arguments are not understood
   */
  public static MaintenanceCommand parse(List<String> args) {
    if (args.equals(List.of("reencrypt"))) {
      return new MaintenanceCommand(Kind.REENCRYPT, null);
    }
    if (args.equals(List.of("sessions", "--all"))) {
      return new MaintenanceCommand(Kind.ALL_SESSIONS, null);
    }
    if (args.equals(List.of("setup-code"))) {
      return new MaintenanceCommand(Kind.SETUP_CODE, null);
    }
    if (args.size() == ADMIN_ARGS
        && args.get(0).equals("admin")
        && List.of("grant", "revoke").contains(args.get(1))
        && args.get(2).equals("--user")
        && !args.get(ADMIN_USER).isBlank()) {
      return new MaintenanceCommand(
          args.get(1).equals("grant") ? Kind.ADMIN_GRANT : Kind.ADMIN_REVOKE, args.get(ADMIN_USER));
    }
    if (isLock(args)) {
      return new MaintenanceCommand(
          Kind.LOCK, args.get(2), args.get(LOCK_NOTE), args.size() > LOCK_ARGS);
    }
    if (args.size() == SESSIONS_OF_USER_ARGS
        && List.of("reset-code", "unlock").contains(args.get(0))
        && args.get(1).equals("--user")
        && !args.get(2).isBlank()) {
      return new MaintenanceCommand(
          args.get(0).equals("unlock") ? Kind.UNLOCK : Kind.RESET_CODE, args.get(2));
    }
    if (args.size() == SESSIONS_OF_USER_ARGS
        && args.get(0).equals("sessions")
        && args.get(1).equals("--user")
        && !args.get(2).isBlank()) {
      return new MaintenanceCommand(Kind.SESSIONS_OF_USER, args.get(2));
    }
    throw new IllegalArgumentException(USAGE);
  }

  /**
   * The properties that start the command in the application context.
   *
   * @return property name to value
   */
  Map<String, Object> properties() {
    Map<String, Object> properties = new HashMap<>();
    properties.put(COMMAND, kind.name());
    if (user != null) {
      properties.put(USER, user);
    }
    if (note != null) {
      properties.put(NOTE, note);
      properties.put(CONFIRM, Boolean.toString(confirmLastAdministrator));
    }
    return properties;
  }

  /**
   * Tells whether the arguments are {@code lock --user NAME --note TEXT
   * [--confirm-last-administrator]}.
   *
   * @param args the arguments
   * @return true if so
   */
  private static boolean isLock(List<String> args) {
    return (args.size() == LOCK_ARGS
            || (args.size() == LOCK_ARGS + 1 && args.get(LOCK_ARGS).equals(CONFIRM_FLAG)))
        && args.get(0).equals("lock")
        && args.get(1).equals("--user")
        && !args.get(2).isBlank()
        && args.get(LOCK_NOTE - 1).equals("--note")
        && !args.get(LOCK_NOTE).isBlank();
  }
}
