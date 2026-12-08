package de.vera.next.retention.internal;

import java.util.List;
import java.util.Map;

/**
 * A command of the retention process, read from the command line (004 contracts/modules.md).
 *
 * <pre>
 *   run        run the retention rules once (daily by the scheduler of the platform)
 *   status     show the overview for the operator, without mandate numbers and notes (FR-009)
 *   restored   mark the database as restored from a backup (FR-016, research R12)
 * </pre>
 *
 * @param kind the command
 */
public record RetentionCommand(Kind kind) {

  /** Property carrying the command into the application context. */
  public static final String COMMAND = "vera.retention.command";

  /** Property telling that the context is the retention process. */
  public static final String PROCESS = "vera.retention.process";

  /** Usage text. */
  public static final String USAGE = "Aufruf: run | status | restored";

  /** Kinds of commands. */
  public enum Kind {
    /** Run the retention rules once. */
    RUN,
    /** Show the overview for the operator. */
    STATUS,
    /** Mark the database as restored from a backup. */
    RESTORED
  }

  /**
   * Reads the command line.
   *
   * @param args the arguments
   * @return the command
   * @throws IllegalArgumentException with the usage text for anything else
   */
  public static RetentionCommand parse(List<String> args) {
    if (args.size() != 1) {
      throw new IllegalArgumentException(USAGE);
    }
    return switch (args.getFirst()) {
      case "run" -> new RetentionCommand(Kind.RUN);
      case "status" -> new RetentionCommand(Kind.STATUS);
      case "restored" -> new RetentionCommand(Kind.RESTORED);
      default -> throw new IllegalArgumentException(USAGE);
    };
  }

  /**
   * Returns the properties that carry the command into the application context.
   *
   * @return the properties
   */
  public Map<String, Object> properties() {
    return Map.of(COMMAND, kind.name(), PROCESS, "true");
  }
}
