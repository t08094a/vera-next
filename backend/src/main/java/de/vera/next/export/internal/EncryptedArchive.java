package de.vera.next.export.internal;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import net.lingala.zip4j.model.enums.AesVersion;
import net.lingala.zip4j.model.enums.CompressionMethod;
import net.lingala.zip4j.model.enums.EncryptionMethod;

/**
 * ZIP archive whose entries are encrypted with AES-256 after WinZip-AES (spec 005 FR-012; research
 * R4; ADR 0011). Written as a stream, so the size of an export does not depend on memory. The only
 * class that uses zip4j (contracts/modules.md, architecture rules).
 *
 * <p>Use one entry after the other: open it with {@link #entry(String)}, write, close it.
 */
final class EncryptedArchive implements AutoCloseable {

  private final ZipOutputStream zip;
  private final char[] password;
  private boolean entryOpen;

  /**
   * Opens the archive.
   *
   * @param zip the stream of zip4j
   * @param password the password; cleared on close
   */
  private EncryptedArchive(ZipOutputStream zip, char[] password) {
    this.zip = zip;
    this.password = password;
  }

  /**
   * Creates a new archive file.
   *
   * @param file the file; must not exist
   * @param password the password; the archive clears the array when closed
   * @return the open archive
   * @throws IOException if the file cannot be created
   */
  static EncryptedArchive create(Path file, char[] password) throws IOException {
    OutputStream out = Files.newOutputStream(file, java.nio.file.StandardOpenOption.CREATE_NEW);
    try {
      return new EncryptedArchive(new ZipOutputStream(out, password), password);
    } catch (IOException | RuntimeException failure) {
      out.close();
      throw failure;
    }
  }

  /**
   * Starts an entry. Closing the returned stream ends the entry, not the archive.
   *
   * @param name the name of the entry
   * @return the stream for the content
   * @throws IOException if the entry cannot be started
   */
  OutputStream entry(String name) throws IOException {
    if (entryOpen) {
      throw new IllegalStateException("previous entry not closed");
    }
    ZipParameters parameters = new ZipParameters();
    parameters.setFileNameInZip(name);
    parameters.setCompressionMethod(CompressionMethod.DEFLATE);
    parameters.setEncryptFiles(true);
    parameters.setEncryptionMethod(EncryptionMethod.AES);
    parameters.setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256);
    parameters.setAesVersion(AesVersion.TWO);
    zip.putNextEntry(parameters);
    entryOpen = true;
    return new FilterOutputStream(zip) {
      private boolean closed;

      @Override
      public void write(byte[] bytes, int offset, int length) throws IOException {
        out.write(bytes, offset, length);
      }

      @Override
      public void close() throws IOException {
        if (!closed) {
          closed = true;
          flush();
          zip.closeEntry();
          entryOpen = false;
        }
      }
    };
  }

  /**
   * Finishes the archive and clears the password.
   *
   * @throws IOException if the archive cannot be finished
   */
  @Override
  public void close() throws IOException {
    try {
      zip.close();
    } finally {
      Arrays.fill(password, '\0');
    }
  }
}
