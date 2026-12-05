package de.vera.next.maintenance;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Runs the command given by {@link MaintenanceApplication}; exists only in the maintenance context,
 * never in the web application.
 */
@Component
@ConditionalOnProperty(MaintenanceCommand.COMMAND)
class MaintenanceRunner implements ApplicationRunner, ExitCodeGenerator {

  private final MaintenanceOperations operations;
  private final MaintenanceCommand command;
  private int exitCode = 1;

  /**
   * Creates the runner.
   *
   * @param operations the procedures
   * @param kind the command from the properties
   * @param user the user name from the properties, if any
   * @param note the note from the properties, if any
   * @param confirm whether the last capable administrator may be locked
   */
  MaintenanceRunner(
      MaintenanceOperations operations,
      @Value("${" + MaintenanceCommand.COMMAND + "}") MaintenanceCommand.Kind kind,
      @Value("${" + MaintenanceCommand.USER + ":#{null}}") @Nullable String user,
      @Value("${" + MaintenanceCommand.NOTE + ":#{null}}") @Nullable String note,
      @Value("${" + MaintenanceCommand.CONFIRM + ":false}") boolean confirm) {
    this.operations = operations;
    this.command = new MaintenanceCommand(kind, user, note, confirm);
  }

  /**
   * Runs the command and prints its summary.
   *
   * @param args not used; the command comes from the properties
   */
  @Override
  @SuppressWarnings("SystemOut") // the summary is the answer of a command line tool
  public void run(ApplicationArguments args) {
    System.out.println(operations.run(command));
    exitCode = 0;
  }

  /**
   * Exit code of the tool: 0 after success, otherwise 1.
   *
   * @return the exit code
   */
  @Override
  public int getExitCode() {
    return exitCode;
  }
}
