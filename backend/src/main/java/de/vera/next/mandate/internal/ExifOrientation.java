package de.vera.next.mandate.internal;

/**
 * Reads the EXIF orientation of a JPEG (tag 0x0112 in IFD0 of the APP1 segment), so a photo taken
 * upright stays upright after its metadata is dropped (research R4).
 *
 * <p>Reads only within the bounds of the given bytes; anything unexpected means orientation 1.
 */
final class ExifOrientation {

  /** Orientation without turning. */
  static final int UPRIGHT = 1;

  /** Largest orientation value. */
  static final int MAX_ORIENTATION = 8;

  /** First byte of every marker. */
  private static final int MARKER_PREFIX = 0xFF;

  /** Start of scan: image data follows, no further metadata. */
  private static final int START_OF_SCAN = 0xDA;

  /** End of image. */
  private static final int END_OF_IMAGE = 0xD9;

  /** APP1, the segment of EXIF. */
  private static final int APP1 = 0xE1;

  /** Length of marker and length field of a segment. */
  private static final int SEGMENT_HEADER = 4;

  /** Length of {@code Exif\0\0}. */
  private static final int EXIF_HEADER = 6;

  /** Length of the TIFF header. */
  private static final int TIFF_HEADER = 8;

  /** Offset of the IFD0 offset in the TIFF header. */
  private static final int IFD_OFFSET_AT = 4;

  /** Length of an IFD entry. */
  private static final int ENTRY = 12;

  /** Offset of the value in an IFD entry. */
  private static final int VALUE_AT = 8;

  /** Tag of the orientation. */
  private static final int ORIENTATION_TAG = 0x0112;

  /** Bits of a byte. */
  private static final int BYTE_BITS = 8;

  /** Mask of a byte. */
  private static final int BYTE_MASK = 0xFF;

  /** Bits of a 16 bit number. */
  private static final int SHORT_BITS = 16;

  /** Signature of the EXIF segment. */
  private static final byte[] EXIF = {'E', 'x', 'i', 'f', 0, 0};

  /** Utility class. */
  private ExifOrientation() {}

  /**
   * Returns the orientation.
   *
   * @param jpeg the JPEG bytes
   * @return 1 to 8; 1 if none is found
   */
  static int of(byte[] jpeg) {
    int pos = 2;
    while (pos + SEGMENT_HEADER <= jpeg.length) {
      if ((jpeg[pos] & BYTE_MASK) != MARKER_PREFIX) {
        return UPRIGHT;
      }
      int marker = jpeg[pos + 1] & BYTE_MASK;
      if (marker == START_OF_SCAN || marker == END_OF_IMAGE) {
        return UPRIGHT;
      }
      int length = u16(jpeg, pos + 2, false);
      int end = pos + 2 + length;
      if (length < 2 || end > jpeg.length) {
        return UPRIGHT;
      }
      int data = pos + SEGMENT_HEADER;
      if (marker == APP1 && isExif(jpeg, data, end)) {
        return fromTiff(jpeg, data + EXIF_HEADER, end);
      }
      pos = end;
    }
    return UPRIGHT;
  }

  /**
   * Whether the segment starts with {@code Exif\0\0}.
   *
   * @param b the bytes
   * @param at start of the segment data
   * @param end end of the segment
   * @return true if so
   */
  private static boolean isExif(byte[] b, int at, int end) {
    if (at + EXIF_HEADER > end) {
      return false;
    }
    for (int i = 0; i < EXIF_HEADER; i++) {
      if (b[at + i] != EXIF[i]) {
        return false;
      }
    }
    return true;
  }

  /**
   * Reads the orientation from the TIFF structure.
   *
   * @param b the bytes
   * @param tiff start of the TIFF header
   * @param end end of the segment
   * @return the orientation, 1 if none
   */
  private static int fromTiff(byte[] b, int tiff, int end) {
    if (tiff + TIFF_HEADER > end) {
      return UPRIGHT;
    }
    boolean little;
    if (b[tiff] == 'I' && b[tiff + 1] == 'I') {
      little = true;
    } else if (b[tiff] == 'M' && b[tiff + 1] == 'M') {
      little = false;
    } else {
      return UPRIGHT;
    }
    long ifd = tiff + u32(b, tiff + IFD_OFFSET_AT, little);
    if (ifd + 2 > end) {
      return UPRIGHT;
    }
    int entries = u16(b, (int) ifd, little);
    for (int i = 0; i < entries; i++) {
      long entry = ifd + 2 + (long) ENTRY * i;
      if (entry + ENTRY > end) {
        return UPRIGHT;
      }
      if (u16(b, (int) entry, little) == ORIENTATION_TAG) {
        int value = u16(b, (int) entry + VALUE_AT, little);
        return value >= UPRIGHT && value <= MAX_ORIENTATION ? value : UPRIGHT;
      }
    }
    return UPRIGHT;
  }

  /**
   * Reads an unsigned 16 bit number.
   *
   * @param b the bytes
   * @param at the position
   * @param little whether little endian
   * @return the number
   */
  private static int u16(byte[] b, int at, boolean little) {
    int first = b[at] & BYTE_MASK;
    int second = b[at + 1] & BYTE_MASK;
    return little ? first | (second << BYTE_BITS) : (first << BYTE_BITS) | second;
  }

  /**
   * Reads an unsigned 32 bit number.
   *
   * @param b the bytes
   * @param at the position
   * @param little whether little endian
   * @return the number
   */
  private static long u32(byte[] b, int at, boolean little) {
    long high = u16(b, little ? at + 2 : at, little);
    long low = u16(b, little ? at : at + 2, little);
    return (high << SHORT_BITS) | low;
  }
}
