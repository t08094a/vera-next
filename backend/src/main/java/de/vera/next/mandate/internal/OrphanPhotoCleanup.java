package de.vera.next.mandate.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Removes photos that no position refers to any more (010 data-model, T-P7). Replacing, removing a
 * position and every deletion of a mandate remove photos at once; this daily run only catches a
 * photo left behind when the application stopped between storing it and referring to it. The photos
 * of a mandate set to 0,00 € wait for a revocation of the termination (045 FR-009).
 */
@Component
public class OrphanPhotoCleanup {

  private static final Logger LOG = LoggerFactory.getLogger(OrphanPhotoCleanup.class);

  /** Age a photo must have, so that an upload in progress keeps its photo. */
  static final Duration GRACE = Duration.ofHours(1);

  private final MandatePhotoStore photos;
  private final MandateRepository mandates;
  private final ContentProtection protection;
  private final ZeroVersions zeroVersions;
  private final Clock clock;

  /**
   * Creates the run.
   *
   * @param photos the photo collection
   * @param mandates the mandates
   * @param protection decryption of the content
   * @param zeroVersions the version a mandate set to 0,00 € goes back to
   * @param clock time source
   */
  OrphanPhotoCleanup(
      MandatePhotoStore photos,
      MandateRepository mandates,
      ContentProtection protection,
      ZeroVersions zeroVersions,
      Clock clock) {
    this.photos = photos;
    this.mandates = mandates;
    this.protection = protection;
    this.zeroVersions = zeroVersions;
    this.clock = clock;
  }

  /** Runs every night. */
  @Scheduled(cron = "0 20 4 * * *", zone = "Europe/Berlin")
  void nightly() {
    run();
  }

  /**
   * Removes the photos without a position that are older than {@link #GRACE}.
   *
   * @return the number of photos removed
   */
  public long run() {
    Instant before = clock.instant().minus(GRACE);
    long removed = 0;
    for (String mandateId : photos.mandatesWithPhotosBefore(before)) {
      Optional<MandateDocument> mandate = mandates.findWithContent(mandateId);
      Set<String> referenced = new HashSet<>();
      if (mandate.isPresent()) {
        addPhotos(referenced, protection.decrypt(mandate.get()).content());
        zeroVersions
            .contentBefore(mandate.get())
            .ifPresent(content -> addPhotos(referenced, content));
      }
      removed += photos.removeUnreferenced(mandateId, referenced, before);
    }
    if (removed > 0) {
      LOG.info("Removed {} photos without position", removed);
    }
    return removed;
  }

  /**
   * Adds the photos the positions of a content refer to.
   *
   * @param referenced the photos in use
   * @param content the content
   */
  private static void addPhotos(Set<String> referenced, MandateContent content) {
    for (Position position : content.positions()) {
      String photoId = position.photoId();
      if (photoId != null) {
        referenced.add(photoId);
      }
    }
  }
}
