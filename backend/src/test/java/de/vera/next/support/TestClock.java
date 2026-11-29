package de.vera.next.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Adjustable clock for deterministic tests (constitution VII: no reliance on wall-clock time).
 *
 * <p>Time stands still until a test moves it. The zone is Europe/Berlin, the calendar of all
 * deadlines in the specification (for example FR-056, FR-063).
 */
public final class TestClock extends Clock {

  /** Zone of all business deadlines. */
  public static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private volatile Instant now;
  private final ZoneId zone;

  /**
   * Creates a clock at the given local time in Europe/Berlin.
   *
   * @param localTime the starting time as seen in Berlin
   * @return the clock
   */
  public static TestClock atBerlinTime(LocalDateTime localTime) {
    return new TestClock(localTime.atZone(BERLIN).toInstant(), BERLIN);
  }

  /**
   * Creates a clock at the given instant.
   *
   * @param now the starting instant
   * @param zone the zone reported by {@link #getZone()}
   */
  public TestClock(Instant now, ZoneId zone) {
    this.now = now;
    this.zone = zone;
  }

  /**
   * Moves the clock forward.
   *
   * @param duration how far to move; must not be negative
   */
  public void advance(Duration duration) {
    if (duration.isNegative()) {
      throw new IllegalArgumentException("A clock only moves forward: " + duration);
    }
    now = now.plus(duration);
  }

  /**
   * Sets the clock to the given local time in Europe/Berlin.
   *
   * @param localTime the new time as seen in Berlin
   */
  public void setBerlinTime(LocalDateTime localTime) {
    now = localTime.atZone(BERLIN).toInstant();
  }

  /**
   * Returns the zone of this clock.
   *
   * @return the zone
   */
  @Override
  public ZoneId getZone() {
    return zone;
  }

  /**
   * Returns a clock with the same instant in another zone; it moves independently.
   *
   * @param otherZone the zone of the new clock
   * @return the new clock
   */
  @Override
  public Clock withZone(ZoneId otherZone) {
    return new TestClock(now, otherZone);
  }

  /**
   * Returns the current instant of this clock.
   *
   * @return the instant
   */
  @Override
  public Instant instant() {
    return now;
  }
}
