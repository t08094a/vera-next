package de.vera.next.mandate.internal;

import java.util.concurrent.Semaphore;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Limits how many uploaded files are checked at the same time, photos and letters together, so that
 * decoding cannot exhaust the memory (010 T-P3, 030 research R5).
 */
@Component
class UploadSlots {

  /** Files checked at the same time. */
  private static final int PARALLEL = 2;

  private final Semaphore slots = new Semaphore(PARALLEL);

  /**
   * Checks a file as soon as a slot is free.
   *
   * @param check the check
   * @param <T> the result
   * @return the result of the check
   */
  <T> T run(Supplier<T> check) {
    try {
      slots.acquire();
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while waiting for an upload slot");
    }
    try {
      return check.get();
    } finally {
      slots.release();
    }
  }
}
