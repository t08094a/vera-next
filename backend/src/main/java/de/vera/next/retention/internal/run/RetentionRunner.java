package de.vera.next.retention.internal.run;

import de.vera.next.retention.internal.RetentionCommand;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Runs the command given by {@code RetentionApplication}; exists only in the retention process,
 * never in the web application (004 contracts/modules.md).
 */
@Component
@ConditionalOnProperty(name = RetentionCommand.PROCESS, havingValue = "true")
class RetentionRunner implements ApplicationRunner, ExitCodeGenerator {

  private final RetentionOperations operations;
  private final RetentionCommand.Kind kind;
  private int exitCode = 1;

  /**
   * Creates the runner.
   *
   * @param operations the procedures of the run
   * @param kind the command from the properties
   */
  RetentionRunner(
      RetentionOperations operations,
      @Value("${" + RetentionCommand.COMMAND + "}") RetentionCommand.Kind kind) {
    this.operations = operations;
    this.kind = kind;
  }

  /**
   * Runs the command and prints its summary.
   *
   * @param args not used; the command comes from the properties
   */
  @Override
  @SuppressWarnings("SystemOut") // the summary is the answer of a command line tool
  public void run(ApplicationArguments args) {
    RetentionOperations.Outcome outcome = operations.run(kind);
    System.out.println(outcome.summary());
    exitCode = outcome.successful() ? 0 : 1;
  }

  /**
   * Exit code of the process: 0 after success, otherwise 1.
   *
   * @return the exit code
   */
  @Override
  public int getExitCode() {
    return exitCode;
  }
}
