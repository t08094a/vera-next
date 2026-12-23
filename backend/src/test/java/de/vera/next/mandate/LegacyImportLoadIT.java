package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.legacy.LegacyTestFiles;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Load of the import from the old system (024 SC-001, SC-004; plan: Performance Goals): an
 * artificial package of 100 files is previewed and taken over, each in less than 60 seconds, with
 * at most 100 MB of additional memory.
 */
class LegacyImportLoadIT extends MandateIntegrationTest {

  private static final Duration LIMIT = Duration.ofSeconds(60);
  private static final long MEMORY_LIMIT = 100L * 1024 * 1024;

  /**
   * Memory still in use after the last garbage collection of the heap pools: the live data, without
   * garbage waiting for collection.
   *
   * @return bytes
   */
  private static long liveAfterCollection() {
    long used = 0;
    for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
      MemoryUsage usage = pool.getCollectionUsage();
      if (pool.getType() == MemoryType.HEAP && usage != null) {
        used += usage.getUsed();
      }
    }
    return used;
  }

  /** Watches the live data while a request runs. */
  private static final class MemoryWatch implements AutoCloseable {

    private final AtomicLong highest = new AtomicLong();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final Thread thread;

    /** Starts watching. */
    MemoryWatch() {
      thread =
          Thread.ofPlatform()
              .daemon()
              .start(() -> {
                while (running.get()) {
                  highest.accumulateAndGet(liveAfterCollection(), Math::max);
                  try {
                    Thread.sleep(5);
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                  }
                }
              });
    }

    /**
     * The highest live data seen so far.
     *
     * @return bytes
     */
    long highest() {
      return highest.get();
    }

    @Override
    public void close() {
      running.set(false);
      try {
        thread.join();
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
  }

  /** 100 files are previewed and taken over, each step within 60 seconds and 100 MB. */
  @Test
  @DisplayName("Paket mit 100 Dateien: Vorschau und Übernahme je unter 60 s und 100 MB")
  void hundredFiles() throws Exception {
    mongo
        .getCollection("organisation")
        .insertOne(
            new Document("_id", "legacy_import").append("enabled", true).append("version", 1L));
    TrustedPerson person = loggedIn();
    byte[] upload = LegacyTestFiles.read("paket-100.zip");
    System.gc();
    long baseline = liveAfterCollection();

    long start = System.nanoTime();
    MvcResult preview;
    long previewMemory;
    try (MemoryWatch watch = new MemoryWatch()) {
      preview =
          person
              .browser()
              .send(
                  multipart("/api/legacy-import/preview")
                      .file(new MockMultipartFile("file", "paket-100.zip", null, upload)));
      previewMemory = watch.highest() - baseline;
    }
    Duration previewTime = Duration.ofNanos(System.nanoTime() - start);
    assertThat(preview.getResponse().getStatus()).isEqualTo(200);
    List<String> ids = JsonPath.read(body(preview), "$.entries[?(@.status=='IMPORTABLE')].entryId");
    assertThat(ids).hasSize(100);

    StringBuilder decisions = new StringBuilder("[");
    for (String id : ids) {
      decisions.append(decisions.length() > 1 ? "," : "");
      decisions.append("{\"entryId\":\"").append(id).append("\",\"action\":\"IMPORT\"}");
    }
    decisions.append(']');
    start = System.nanoTime();
    MvcResult imported;
    long importMemory;
    try (MemoryWatch watch = new MemoryWatch()) {
      imported =
          person
              .browser()
              .send(
                  multipart("/api/legacy-import")
                      .file(new MockMultipartFile("file", "paket-100.zip", null, upload))
                      .file(
                          new MockMultipartFile(
                              "decisions",
                              "",
                              MediaType.APPLICATION_JSON_VALUE,
                              decisions.toString().getBytes(StandardCharsets.UTF_8))));
      importMemory = watch.highest() - baseline;
    }
    Duration importTime = Duration.ofNanos(System.nanoTime() - start);

    assertThat(imported.getResponse().getStatus()).isEqualTo(200);
    assertThat(count("mandates", new Document())).isEqualTo(100);
    assertThat(previewTime).isLessThan(LIMIT);
    assertThat(importTime).isLessThan(LIMIT);
    assertThat(previewMemory).isLessThan(MEMORY_LIMIT);
    assertThat(importMemory).isLessThan(MEMORY_LIMIT);
  }
}
