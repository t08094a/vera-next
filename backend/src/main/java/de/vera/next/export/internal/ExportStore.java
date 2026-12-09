package de.vera.next.export.internal;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * The directory of the encrypted export files (005 data-model.md, Exportverzeichnis; research R2).
 *
 * <p>Every path is built from the UUID of the export only, never from input text. A file is written
 * as {@code <id>.part} and renamed to {@code <id>.zip} when complete, so a partial file is never
 * handed out. The directory is not part of any backup.
 */
@Component
@ConditionalOnWebApplication
class ExportStore {

  private static final String DONE = ".zip";

  private static final String PART = ".part";

  private static final String HISTORY = ".history";

  /** Names of files of exports; nothing else in the directory is ever deleted. */
  private static final java.util.regex.Pattern OWN_FILE =
      java.util.regex.Pattern.compile(
          "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(zip|part|history)");

  private final Path directory;

  /**
   * Creates the store. A missing directory is created, readable by the application only where
   * supported; an existing one keeps its permissions.
   *
   * @param directory {@code vera.export.directory}
   * @throws IOException if the directory cannot be created
   */
  ExportStore(@Value("${vera.export.directory}") Path directory) throws IOException {
    this.directory = directory.toAbsolutePath().normalize();
    if (Files.isDirectory(this.directory)) {
      return; // provided by the operator, e.g. tmpfs; its permissions stay as they are
    }
    Files.createDirectories(this.directory);
    try {
      Files.setPosixFilePermissions(this.directory, PosixFilePermissions.fromString("rwx------"));
    } catch (UnsupportedOperationException notPosix) {
      // a file system without POSIX permissions
    }
  }

  /**
   * The file while it is written.
   *
   * @param id the export
   * @return the path
   */
  Path part(UUID id) {
    return directory.resolve(id + PART);
  }

  /**
   * The temporary file of the history while the export is written.
   *
   * @param id the export
   * @return the path
   */
  Path history(UUID id) {
    return directory.resolve(id + HISTORY);
  }

  /**
   * Makes the written file available.
   *
   * @param id the export
   * @return the finished file
   * @throws IOException if renaming fails
   */
  Path publish(UUID id) throws IOException {
    Path done = directory.resolve(id + DONE);
    try {
      return Files.move(part(id), done, StandardCopyOption.ATOMIC_MOVE);
    } catch (AtomicMoveNotSupportedException notAtomic) {
      return Files.move(part(id), done);
    }
  }

  /**
   * The finished file, if it exists.
   *
   * @param id the export
   * @return the path
   */
  Optional<Path> ready(UUID id) {
    Path done = directory.resolve(id + DONE);
    return Files.isRegularFile(done) ? Optional.of(done) : Optional.empty();
  }

  /**
   * Deletes all files of an export.
   *
   * @param id the export
   */
  void delete(UUID id) {
    for (String suffix : new String[] {DONE, PART, HISTORY}) {
      try {
        Files.deleteIfExists(directory.resolve(id + suffix));
      } catch (IOException failure) {
        throw new UncheckedIOException(failure);
      }
    }
  }

  /**
   * Creates a new file readable and writable by the application only where the file system supports
   * it, so other local accounts cannot read it even in a directory the operator provided with wider
   * permissions (security-review.md, second review).
   *
   * @param file the file; must not exist
   * @return a stream writing the file
   * @throws IOException if the file exists or cannot be created
   */
  static OutputStream create(Path file) throws IOException {
    try {
      Files.createFile(
          file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
    } catch (UnsupportedOperationException notPosix) {
      Files.createFile(file);
    }
    return Files.newOutputStream(file, StandardOpenOption.WRITE);
  }

  /**
   * The exports that have files in the directory.
   *
   * @return the IDs taken from the names of the own files
   */
  Set<UUID> ids() {
    Set<UUID> ids = new HashSet<>();
    try (DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
      for (Path file : files) {
        String name = file.getFileName().toString();
        if (OWN_FILE.matcher(name).matches()) {
          ids.add(UUID.fromString(name.substring(0, name.indexOf('.'))));
        }
      }
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
    return ids;
  }

  /**
   * Deletes every file of an export in the directory, at the start of the application (research
   * R9). Other files stay, in case the directory is shared by mistake (security-review.md).
   *
   * @return the number of deleted files
   */
  int deleteAll() {
    int deleted = 0;
    try (DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
      for (Path file : files) {
        boolean own = OWN_FILE.matcher(file.getFileName().toString()).matches();
        if (own && Files.isRegularFile(file) && Files.deleteIfExists(file)) {
          deleted++;
        }
      }
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
    return deleted;
  }
}
