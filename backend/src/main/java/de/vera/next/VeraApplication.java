package de.vera.next;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.modulith.Modulithic;

/**
 * Entry point of VERA next: mandate management for the trusted persons of one organisation per
 * instance (FR-009).
 *
 * <p>The application consists of the modules {@code shared}, {@code protection}, {@code audit},
 * {@code identity}, {@code mandate} and {@code web} (contracts/modules.md). Their boundaries are
 * verified by {@code ModuleStructureTest}.
 */
@SpringBootApplication
@Modulithic(sharedModules = "shared")
public class VeraApplication {

  /**
   * Starts the application.
   *
   * @param args command line arguments, passed to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(VeraApplication.class, args);
  }
}
