package de.vera.next.identity.internal;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Argon2id hashing of passwords with limited parallelism (research R4, FR-007, FR-044).
 *
 * <p>Parameters: 19 MiB memory, 2 iterations, parallelism 1 (OWASP recommendation). Each hash needs
 * that memory, so the number of concurrent computations is limited; requests beyond it are refused
 * instead of exhausting the memory. {@link #verifyDummy(CharSequence)} spends the same time for
 * unknown user names, so they cannot be told apart by timing (FR-002).
 */
@Component
public class PasswordHashing {

  private static final int SALT_BYTES = 16;
  private static final int HASH_BYTES = 32;
  private static final int PARALLELISM = 1;
  private static final int MEMORY_KIB = 19 * 1024;
  private static final int ITERATIONS = 2;

  /** Maximum time a request waits for a free hashing slot. */
  private static final long WAIT_SECONDS = 10;

  private final Argon2PasswordEncoder encoder =
      new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, PARALLELISM, MEMORY_KIB, ITERATIONS);

  private final Semaphore slots =
      new Semaphore(Math.max(2, Runtime.getRuntime().availableProcessors()));

  /** Hash of a random value, compared against for unknown accounts. */
  private final String dummyHash = encoder.encode("vera-dummy-password-for-timing");

  /**
   * Hashes a password.
   *
   * @param password the password exactly as entered
   * @return the encoded hash
   */
  public String hash(CharSequence password) {
    return limited(() -> encoder.encode(password));
  }

  /**
   * Checks a password against a stored hash.
   *
   * @param password the entered password
   * @param hash the stored hash
   * @return true if they match
   */
  public boolean matches(CharSequence password, String hash) {
    return Boolean.TRUE.equals(limited(() -> encoder.matches(password, hash)));
  }

  /**
   * Spends the time of a password check without any account; always fails.
   *
   * @param password the entered password
   * @return always false
   */
  public boolean verifyDummy(CharSequence password) {
    matches(password, dummyHash);
    return false;
  }

  /**
   * Runs a computation in one of the limited slots.
   *
   * @param computation the computation
   * @param <T> its result
   * @return the result
   * @throws HashingBusyException if no slot became free in time
   */
  private <T> T limited(java.util.function.Supplier<T> computation) {
    boolean acquired;
    try {
      acquired = slots.tryAcquire(WAIT_SECONDS, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new HashingBusyException();
    }
    if (!acquired) {
      throw new HashingBusyException();
    }
    try {
      return computation.get();
    } finally {
      slots.release();
    }
  }

  /** All hashing slots stayed busy; the request is refused (FR-044). */
  public static final class HashingBusyException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Creates the exception. */
    public HashingBusyException() {
      super("Password hashing is busy");
    }
  }
}
