package de.vera.next.mandate.localdev;

import de.vera.next.mandate.PositionTemplates;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.legacy.LegacyFileDecryptor;
import de.vera.next.mandate.internal.legacy.LegacyFileUnreadableException;
import de.vera.next.mandate.internal.legacy.LegacyMandate;
import de.vera.next.mandate.internal.legacy.LegacyMandateMapper;
import de.vera.next.mandate.internal.legacy.SqliteReader;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.organisation.MandateLimits;
import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

/**
 * Checks a real backup of the old system in memory and prints numbers only (024 research R4, spec
 * FR-015): files, files that could be taken over, rejections by reason, hints by kind and
 * deviations per sum between the mapping and the table {@code sums} of the old system.
 *
 * <p>Nothing of the contents is printed and no file is written. Encrypted files ({@code *.vera})
 * need the key in {@code VERA_LEGACY_IMPORT_KEY}; files that are already decrypted SQLite databases
 * are read as they are. Only for local use: {@code ./gradlew -p backend legacyBackupCheck
 * -Pdir=<directory>}; never with results in the repository.
 */
public final class LegacyBackupCheck {

  /** Columns of the sums of the last print and the field of VERA next to compare. */
  private static final Map<String, String> SUMS =
      Map.of(
          "KatEins", "harvestValue",
          "KatZweiA", "deadStock",
          "KatZweiB", "deadStockCommercial",
          "KatZweiC", "deadStockSingleItems",
          "KatDrei", "livestock",
          "KatVier", "householdContents",
          "KatFuenf", "precautionaryCover",
          "KatSechs", "fireBrigadeCosts",
          "KatSieben", "clearanceAndSalvageCosts");

  /** Most positions until an administrator changes it (024). */
  private static final int DEFAULT_MAX_POSITIONS = 5000;

  /** First new mandate number until an administrator changes it (024). */
  private static final int DEFAULT_FIRST_MANDATE_NUMBER = 30_000;

  /** The default limits of the check limits (024). */
  private static final MandateLimits LIMITS =
      new MandateLimits() {
        @Override
        public int maxPositions() {
          return DEFAULT_MAX_POSITIONS;
        }

        @Override
        public int firstMandateNumber() {
          return DEFAULT_FIRST_MANDATE_NUMBER;
        }
      };

  private final Map<String, Integer> counts = new TreeMap<>();

  /** Utility entry point only. */
  private LegacyBackupCheck() {}

  /**
   * Runs the check.
   *
   * @param args the directory of the backup
   * @throws IOException if the directory cannot be read
   */
  public static void main(String[] args) throws IOException {
    if (args.length != 1) {
      throw new IllegalArgumentException("Usage: LegacyBackupCheck <directory>");
    }
    String key = System.getenv("VERA_LEGACY_IMPORT_KEY");
    LegacyFileDecryptor decryptor =
        key == null || key.isEmpty()
            ? null
            : new LegacyFileDecryptor(key.getBytes(StandardCharsets.UTF_8));
    LegacyBackupCheck check = new LegacyBackupCheck();
    List<Path> files;
    try (Stream<Path> listed = Files.list(Path.of(args[0]))) {
      files = listed.filter(Files::isRegularFile).sorted().toList();
    }
    for (Path file : files) {
      check.check(Files.readAllBytes(file), decryptor);
    }
    check.print(System.out);
  }

  /**
   * Checks one file and counts the outcome.
   *
   * @param bytes the file
   * @param decryptor the decryptor, or {@code null} without key
   */
  private void check(byte[] bytes, @Nullable LegacyFileDecryptor decryptor) {
    byte[] plain;
    boolean decrypted = !startsWithSqlite(bytes);
    if (!decrypted) {
      plain = bytes;
    } else if (decryptor == null) {
      count("files.skipped.encryptedWithoutKey");
      return;
    } else {
      try {
        plain = decryptor.decrypt(bytes);
      } catch (LegacyFileUnreadableException e) {
        count("files.skipped.notReadable");
        return;
      }
    }
    count("files");
    Clock clock = Clock.system(java.time.ZoneId.of("Europe/Berlin"));
    LegacyMandateMapper mapper =
        new LegacyMandateMapper(
            new MandateInputValidator(clock),
            new PositionValidator(clock),
            clock,
            LIMITS,
            new StaticListableBeanFactory().getBeanProvider(PositionTemplates.class));
    LegacyMandate mapped;
    try {
      mapped = mapper.map(plain, LocalDate.now(clock));
    } catch (LegacyFileUnreadableException e) {
      count("rejected.FILE_UNREADABLE");
      return;
    } finally {
      if (decrypted) {
        Arrays.fill(plain, (byte) 0);
      }
    }
    mapped.errors().forEach(error -> count("rejected." + error.code() + field(error)));
    mapped.notes().forEach(note -> count("notes." + note.code()));
    if (mapped.mandateNumber() == null) {
      count("needsMandateNumber");
    }
    if (mapped.printValidFrom() == null) {
      count("needsValidFrom");
    }
    MandateContent content = mapped.content();
    if (content == null) {
      return;
    }
    count("importable");
    if (content.positions().size() > LIMITS.maxPositions()) {
      count("positions.overLimit");
    }
    compareSums(bytes, decryptor, content);
  }

  /**
   * Counts the sums that differ from the last print of the old system.
   *
   * @param bytes the file
   * @param decryptor the decryptor
   * @param content the mapped mandate
   */
  private void compareSums(
      byte[] bytes, @Nullable LegacyFileDecryptor decryptor, MandateContent content) {
    boolean decrypted = !startsWithSqlite(bytes) && decryptor != null;
    byte[] plain = decrypted && decryptor != null ? decryptor.decrypt(bytes) : bytes;
    try {
      SqliteReader.Row last = null;
      String lastDate = "";
      for (SqliteReader.Row print : new SqliteReader(plain).table("print")) {
        String date = print.text("Datum");
        if (date != null && date.compareTo(lastDate) >= 0) {
          last = print;
          lastDate = date;
        }
      }
      if (last == null) {
        return;
      }
      Map<String, BigDecimal> mapped = content.insuredSums().byField();
      for (Map.Entry<String, String> sum : SUMS.entrySet()) {
        BigDecimal legacy = euros(last.text(sum.getKey()));
        BigDecimal next = mapped.get(sum.getValue());
        if (legacy == null || next == null) {
          count("print." + sum.getKey() + ".unreadable");
        } else if (legacy.compareTo(next) > 0) {
          count("print." + sum.getKey() + ".higherInPrint");
        } else if (legacy.compareTo(next) < 0) {
          count("print." + sum.getKey() + ".lowerInPrint");
        }
      }
    } finally {
      if (decrypted) {
        Arrays.fill(plain, (byte) 0);
      }
    }
  }

  /**
   * The field of an error of invalid fields, for the count.
   *
   * @param error the error
   * @return a dot and the field, or nothing
   */
  private static String field(LegacyMandate.Message error) {
    String detail = error.detail();
    return "INVALID_FIELDS".equals(error.code()) && detail != null ? "." + detail : "";
  }

  /**
   * Whole euros of the old system with dots as thousands separators.
   *
   * @param text the text
   * @return the amount, or {@code null} if it is none
   */
  private static @Nullable BigDecimal euros(@Nullable String text) {
    if (text == null || text.isBlank()) {
      return BigDecimal.ZERO;
    }
    String digits = text.strip().replace(".", "");
    return digits.chars().allMatch(Character::isDigit) ? new BigDecimal(digits) : null;
  }

  /**
   * Whether bytes are a decrypted SQLite database.
   *
   * @param bytes the file
   * @return {@code true} for the SQLite header
   */
  private static boolean startsWithSqlite(byte[] bytes) {
    byte[] header = "SQLite format 3\0".getBytes(StandardCharsets.UTF_8);
    return bytes.length >= header.length
        && Arrays.equals(bytes, 0, header.length, header, 0, header.length);
  }

  /**
   * Counts one occurrence.
   *
   * @param key what is counted
   */
  private void count(String key) {
    counts.merge(key, 1, Integer::sum);
  }

  /**
   * Prints the counts, sorted by key; never contents.
   *
   * @param out the output
   */
  private void print(PrintStream out) {
    List<String> lines = new ArrayList<>();
    counts.forEach((key, value) -> lines.add(key + " = " + value));
    lines.forEach(out::println);
  }
}
