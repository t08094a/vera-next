package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.LetterReference.MediaType;

/**
 * The bytes of a checked file with the format found (030 FR-012, 044 FR-005). A class instead of a
 * record, so the bytes neither appear in a text nor are compared by accident.
 */
public final class ScannedFile {

  private final MediaType mediaType;
  private final byte[] content;

  /**
   * Holds the bytes without a copy; a copy of 10 MB would serve no one.
   *
   * @param mediaType the format found
   * @param content the bytes: a PDF unchanged, an image rewritten without metadata
   */
  ScannedFile(MediaType mediaType, byte[] content) {
    this.mediaType = mediaType;
    this.content = content;
  }

  /**
   * The format.
   *
   * @return the format found when it was checked
   */
  public MediaType mediaType() {
    return mediaType;
  }

  /**
   * The bytes.
   *
   * @return the bytes, not a copy
   */
  public byte[] content() {
    return content;
  }
}
