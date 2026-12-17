package de.vera.next.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.FactorGrantedAuthority;

/** Unit tests of the shared kernel types (tasks.md T017). */
class SharedTypesTest {

  /** A user ID wraps a UUID and can be read back from its text form. */
  @Test
  @DisplayName("UserId aus UUID und Text")
  void userIdRoundTripsThroughText() {
    UUID value = UUID.randomUUID();

    UserId id = UserId.of(value);

    assertThat(UserId.parse(id.toString())).isEqualTo(id);
    assertThat(id.value()).isEqualTo(value);
  }

  /** Malformed user IDs are rejected instead of being guessed. */
  @Test
  @DisplayName("ungültige UserId wird abgewiesen")
  void rejectsMalformedUserId() {
    assertThatThrownBy(() -> UserId.parse("kein-uuid"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** New user IDs are random. */
  @Test
  @DisplayName("neue UserIds sind zufällig")
  void newUserIdsAreRandom() {
    assertThat(UserId.random()).isNotEqualTo(UserId.random());
  }

  /** The role and factor names match the ones Spring Security uses. */
  @Test
  @DisplayName("Rolle und Faktoren stimmen mit Spring Security überein")
  void authoritiesMatchSpringSecurity() {
    assertThat(Authorities.TRUSTED_PERSON_ROLE).isEqualTo("ROLE_TRUSTED_PERSON");
    assertThat(Authorities.TRUSTED_PERSON).isEqualTo("TRUSTED_PERSON");
    assertThat(Authorities.PASSWORD_FACTOR).isEqualTo(FactorGrantedAuthority.PASSWORD_AUTHORITY);
    assertThat(Authorities.PASSKEY_FACTOR).isEqualTo(FactorGrantedAuthority.WEBAUTHN_AUTHORITY);
  }

  /** A conflict carries its code from the contract. */
  @Test
  @DisplayName("Konflikt mit Code")
  void stateConflictCarriesCode() {
    StateConflictException conflict = new StateConflictException("STALE_VERSION");

    assertThat(conflict.code()).isEqualTo("STALE_VERSION");
    assertThat(conflict).hasMessageContaining("STALE_VERSION");
  }

  /** Conflict codes follow the upper case format of the contract. */
  @Test
  @DisplayName("Konfliktcode im Format des Vertrags")
  void rejectsMalformedConflictCode() {
    assertThatThrownBy(() -> new StateConflictException("stale version"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** The format check needs no stack per part of the code, so a long code cannot overflow it. */
  @Test
  @DisplayName("sehr langer Konfliktcode ohne Stapelüberlauf")
  void checksLongConflictCode() {
    String code = "A" + "_B".repeat(50_000);

    assertThat(new StateConflictException(code).code()).isEqualTo(code);
    assertThatThrownBy(() -> new StateConflictException(code + "_"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** Field errors name field and code, never the rejected value. */
  @Test
  @DisplayName("Feldfehler nennen Feld und Code, nie den Wert")
  void validationErrorsNameFieldAndCodeOnly() {
    ValidationFailedException failure =
        new ValidationFailedException(
            List.of(
                new ValidationFailedException.FieldError("bankAccount.iban", "INVALID_CHECKSUM")));

    assertThat(failure.errors())
        .containsExactly(
            new ValidationFailedException.FieldError("bankAccount.iban", "INVALID_CHECKSUM"));
    assertThat(failure.getMessage()).contains("bankAccount.iban").contains("INVALID_CHECKSUM");
  }

  /** A validation failure without any field error is a programming error. */
  @Test
  @DisplayName("Validierungsfehler ohne Feldfehler ist unzulässig")
  void validationFailureNeedsErrors() {
    assertThatThrownBy(() -> new ValidationFailedException(List.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** The error list cannot be changed afterwards. */
  @Test
  @DisplayName("Feldfehler sind unveränderlich")
  void validationErrorsAreImmutable() {
    ValidationFailedException failure =
        new ValidationFailedException(
            List.of(new ValidationFailedException.FieldError("validFrom", "REQUIRED")));

    assertThatThrownBy(() -> failure.errors().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  /** The "not accessible" answer reveals nothing about the resource. */
  @Test
  @DisplayName("nicht zugänglich ohne Angaben zur Ressource")
  void notAccessibleRevealsNothing() {
    assertThat(new ResourceNotAccessibleException()).hasMessage("Resource not accessible");
  }

  /** The exceeded limit names only the kind of use. */
  @Test
  @DisplayName("überschrittene Mengengrenze nennt nur die Art")
  void usageLimitExceededNamesKind() {
    UsageLimitExceededException exceeded =
        new UsageLimitExceededException(UsageKind.MANDATE_CREATE);

    assertThat(exceeded.kind()).isEqualTo(UsageKind.MANDATE_CREATE);
    assertThat(exceeded).hasMessageContaining("MANDATE_CREATE");
  }
}
