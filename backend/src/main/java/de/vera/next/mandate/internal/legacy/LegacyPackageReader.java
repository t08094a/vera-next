package de.vera.next.mandate.internal.legacy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.jspecify.annotations.Nullable;

/**
 * Reads an upload of the old system in memory (024 FR-004, FR-012, research R3): a ZIP package,
 * recognised by its signature, or else a single file. Nothing is ever written to disk.
 *
 * <p>Only entries ending in {@code .vera} without a path outside the package are files; other
 * entries are skipped and named. Fixed limits stop ZIP bombs while reading: 500 entries, 2 MB per
 * file, 200 MB unpacked in total and a ratio of at most 100 between unpacked and packed size. A
 * first pass checks the whole package without keeping anything, so a package is either rejected
 * before the first file is handed out or read completely; the second pass hands out one file after
 * another (threats T-A1, T-A2).
 */
public final class LegacyPackageReader {

  /** Largest file of the old system after unpacking. */
  public static final int MAX_FILE_BYTES = 2 * 1024 * 1024;

  /** Most entries of a package, of all kinds. */
  public static final int MAX_ENTRIES = 500;

  /** Most unpacked bytes of a package, counted while reading. */
  public static final long MAX_UNPACKED_BYTES = 200L * 1024 * 1024;

  /** Highest ratio of unpacked to packed size of an entry. */
  public static final int MAX_RATIO = 100;

  /** Longest name shown in the preview. */
  public static final int MAX_NAME = 255;

  /** Below this size the ratio of an entry is not judged; headers distort small entries. */
  private static final int RATIO_FROM = 64 * 1024;

  private static final int CHUNK = 8192;

  /** Signature of a local file header of a ZIP file. */
  private static final byte[] ZIP_ENTRY = {'P', 'K', 3, 4};

  /** Signature of the end of an empty ZIP file. */
  private static final byte[] ZIP_EMPTY = {'P', 'K', 5, 6};

  private final long maxUnpacked;

  /** Creates the reader with the limits of 024 FR-012. */
  public LegacyPackageReader() {
    this(MAX_UNPACKED_BYTES);
  }

  /**
   * Creates the reader with a lower total limit, for tests.
   *
   * @param maxUnpacked most unpacked bytes of a package
   */
  LegacyPackageReader(long maxUnpacked) {
    this.maxUnpacked = maxUnpacked;
  }

  /**
   * A file of the upload.
   *
   * @param id SHA-256 of the encrypted file in hexadecimal; connects preview and import
   * @param name name in the package or of the upload, at most 255 characters, only for the display
   * @param content the encrypted file, or {@code null} if it is too large
   * @param error {@code TOO_LARGE}, or {@code null}
   */
  @SuppressWarnings("ArrayRecordComponent")
  public record Entry(String id, String name, byte @Nullable [] content, @Nullable String error) {

    /**
     * Equal with the same ID, name, content and error.
     *
     * @param other the other object
     * @return whether both are equal
     */
    @Override
    public boolean equals(@Nullable Object other) {
      return other instanceof Entry entry
          && id.equals(entry.id)
          && name.equals(entry.name)
          && Arrays.equals(content, entry.content)
          && Objects.equals(error, entry.error);
    }

    /**
     * Hash of ID, name, content and error.
     *
     * @return the hash
     */
    @Override
    public int hashCode() {
      return Objects.hash(id, name, Arrays.hashCode(content), error);
    }

    /**
     * Names ID, size and error only, never the content or the name.
     *
     * @return the text
     */
    @Override
    public String toString() {
      return "Entry[id="
          + id
          + ", bytes="
          + (content == null ? 0 : content.length)
          + ", error="
          + error
          + "]";
    }
  }

  /**
   * Reads an upload and hands out its files one after another.
   *
   * @param upload the uploaded bytes
   * @param uploadName name of the uploaded file, used for a single file
   * @param each receives each file
   * @return names of skipped entries: other kinds, paths outside the package, repeated files
   * @throws LegacyPackageRejectedException if the package as a whole is rejected
   */
  public List<String> read(byte[] upload, String uploadName, Consumer<Entry> each) {
    if (!isZip(upload)) {
      String id = sha256(upload);
      String name = displayName(uploadName);
      each.accept(
          upload.length > MAX_FILE_BYTES
              ? new Entry(id, name, null, "TOO_LARGE")
              : new Entry(id, name, upload, null));
      return List.of();
    }
    walk(upload, null);
    List<String> skipped = new ArrayList<>();
    walk(upload, new Handout(each, skipped));
    return List.copyOf(skipped);
  }

  /**
   * Reads all entries, checks the limits and hands out files if asked to.
   *
   * @param upload the package
   * @param handout where files and skipped names go, or {@code null} for the check only
   */
  private void walk(byte[] upload, @Nullable Handout handout) {
    CountingStream counted = new CountingStream(new ByteArrayInputStream(upload));
    long total = 0;
    int entries = 0;
    int files = 0;
    Set<String> seen = new HashSet<>();
    byte[] buffer = new byte[CHUNK];
    try (ZipInputStream zip = new ZipInputStream(counted)) {
      for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
        if (++entries > MAX_ENTRIES) {
          throw new LegacyPackageRejectedException("TOO_MANY_ENTRIES");
        }
        String name = entry.getName();
        boolean file = !entry.isDirectory() && isVera(name) && inside(name);
        long packedFrom = counted.count();
        MessageDigest digest = file ? sha256() : null;
        ByteArrayOutputStream content =
            file && handout != null ? new ByteArrayOutputStream() : null;
        long unpacked = 0;
        for (int read = zip.read(buffer); read > 0; read = zip.read(buffer)) {
          unpacked += read;
          total += read;
          if (total > maxUnpacked) {
            throw new LegacyPackageRejectedException("TOO_LARGE_UNPACKED");
          }
          long packed = Math.max(1, counted.count() - packedFrom);
          if (unpacked >= RATIO_FROM && unpacked > MAX_RATIO * packed) {
            throw new LegacyPackageRejectedException("SUSPICIOUS_RATIO");
          }
          if (digest != null) {
            digest.update(buffer, 0, read);
          }
          if (content != null && unpacked <= MAX_FILE_BYTES) {
            content.write(buffer, 0, read);
          }
        }
        if (entry.isDirectory()) {
          continue;
        }
        if (digest == null) {
          if (handout != null) {
            handout.skipped().add(displayName(name));
          }
          continue;
        }
        files++;
        String id = HexFormat.of().formatHex(digest.digest());
        if (handout == null) {
          continue;
        }
        if (!seen.add(id)) {
          handout.skipped().add(displayName(name));
        } else if (unpacked > MAX_FILE_BYTES || content == null) {
          handout.each().accept(new Entry(id, displayName(name), null, "TOO_LARGE"));
        } else {
          handout.each().accept(new Entry(id, displayName(name), content.toByteArray(), null));
        }
      }
    } catch (IOException | IllegalArgumentException e) {
      throw new LegacyPackageRejectedException("NOT_A_ZIP");
    }
    if (files == 0) {
      throw new LegacyPackageRejectedException("NO_VERA_FILES");
    }
  }

  /**
   * SHA-256 of bytes in hexadecimal.
   *
   * @param bytes the bytes
   * @return 64 lower-case hexadecimal digits
   */
  public static String sha256(byte[] bytes) {
    return HexFormat.of().formatHex(sha256().digest(bytes));
  }

  /**
   * A new SHA-256 digest.
   *
   * @return the digest
   */
  private static MessageDigest sha256() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is not available", e);
    }
  }

  /**
   * Whether the bytes begin with the signature of a ZIP file or of an empty ZIP file.
   *
   * @param upload the bytes
   * @return {@code true} for a package
   */
  private static boolean isZip(byte[] upload) {
    if (upload.length < ZIP_ENTRY.length) {
      return false;
    }
    byte[] start = Arrays.copyOf(upload, ZIP_ENTRY.length);
    return Arrays.equals(start, ZIP_ENTRY) || Arrays.equals(start, ZIP_EMPTY);
  }

  /**
   * Whether a name ends in {@code .vera}, in any case.
   *
   * @param name the name of the entry
   * @return {@code true} for a file of the old system
   */
  private static boolean isVera(String name) {
    return name.toLowerCase(Locale.ROOT).endsWith(".vera");
  }

  /**
   * Whether a name stays inside the package: no leading slash, no drive, no segment {@code ..}.
   *
   * @param name the name of the entry
   * @return {@code true} if it is safe
   */
  static boolean inside(String name) {
    String path = name.replace('\\', '/');
    if (path.startsWith("/") || (path.length() >= 2 && path.charAt(1) == ':')) {
      return false;
    }
    for (String segment : path.split("/", -1)) {
      if (segment.equals("..")) {
        return false;
      }
    }
    return true;
  }

  /**
   * A name for the display: control characters replaced, at most 255 characters.
   *
   * @param name the name
   * @return the shown name
   */
  static String displayName(String name) {
    StringBuilder shown = new StringBuilder();
    name.codePoints()
        .limit(MAX_NAME)
        .forEach(c -> shown.appendCodePoint(Character.isISOControl(c) ? '?' : c));
    return shown.isEmpty() ? "?" : shown.toString();
  }

  /**
   * Where the second pass puts files and skipped names.
   *
   * @param each receives each file
   * @param skipped names of skipped entries
   */
  private record Handout(Consumer<Entry> each, List<String> skipped) {}

  /** Counts the bytes taken from the packed input. */
  private static final class CountingStream extends FilterInputStream {

    private long count;

    /**
     * Wraps the packed input.
     *
     * @param in the input
     */
    CountingStream(InputStream in) {
      super(in);
    }

    /**
     * The bytes taken so far.
     *
     * @return the number
     */
    long count() {
      return count;
    }

    @Override
    public int read() throws IOException {
      int b = super.read();
      if (b >= 0) {
        count++;
      }
      return b;
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
      int read = super.read(b, off, len);
      if (read > 0) {
        count += read;
      }
      return read;
    }

    @Override
    public long skip(long n) throws IOException {
      long skipped = super.skip(n);
      count += skipped;
      return skipped;
    }
  }
}
