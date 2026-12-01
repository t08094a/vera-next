package de.vera.next.protection;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.protection.internal.ProtectionConfiguration;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.modulith.test.ApplicationModuleTest;

/**
 * Module test of {@code protection} (tasks.md T020, constitution VII): the module starts on its own
 * and is used only through {@link DataProtector}.
 */
@ApplicationModuleTest
class ProtectionModuleTest {

  @Autowired private DataProtector protector;

  @Autowired private ApplicationContext context;

  /** Encryption works through the public API with the configured test keyset. */
  @Test
  @DisplayName("Verschlüsseln und Entschlüsseln über die veröffentlichte Schnittstelle")
  void protectsThroughPublishedApi() {
    WrappedDataKey key = protector.newDataKey();
    ProtectionContext context = new ProtectionContext("mandate", "module-test");

    byte[] ciphertext = protector.encrypt("Inhalt".getBytes(UTF_8), key, context);

    assertThat(protector.decrypt(ciphertext, key, context)).isEqualTo("Inhalt".getBytes(UTF_8));
  }

  /** Only the protector is visible as a bean of the module's API. */
  @Test
  @DisplayName("das Modul stellt genau einen DataProtector bereit")
  void exposesOneProtector() {
    assertThat(context.getBeansOfType(DataProtector.class)).hasSize(1);
  }

  /** Without a keyset the application does not start (FR-040). */
  @Test
  @DisplayName("ohne Schlüsselsatz kein Start")
  void refusesToStartWithoutKeyset() {
    new ApplicationContextRunner()
        .withUserConfiguration(ProtectionTestBoot.class)
        .run(started -> assertThat(started).hasFailed());
  }

  /** The keyset is read from the environment variable as JSON text. */
  @Test
  @DisplayName("Schlüsselsatz aus der Umgebungsvariable als JSON")
  void readsKeysetFromEnvironmentJson() throws Exception {
    String json = Files.readString(Path.of("src/test/resources/test-keyset.json"));

    new ApplicationContextRunner()
        .withUserConfiguration(ProtectionTestBoot.class)
        .withPropertyValues("vera.encryption.keyset=" + json)
        .run(started -> assertThat(started).hasSingleBean(DataProtector.class));
  }

  /** A keyset that is not an AEAD keyset is rejected at start. */
  @Test
  @DisplayName("ungültiger Schlüsselsatz verhindert den Start")
  void refusesInvalidKeyset() {
    new ApplicationContextRunner()
        .withUserConfiguration(ProtectionTestBoot.class)
        .withPropertyValues("vera.encryption.keyset={\"primaryKeyId\":1,\"key\":[]}")
        .run(started -> {
          assertThat(started).hasFailed();
          assertThatThrownBy(() -> started.getBean(DataProtector.class))
              .isInstanceOf(IllegalStateException.class);
        });
  }

  /** Minimal configuration that loads only the protection configuration. */
  @EnableConfigurationProperties
  static class ProtectionTestBoot extends ProtectionConfiguration {}
}
