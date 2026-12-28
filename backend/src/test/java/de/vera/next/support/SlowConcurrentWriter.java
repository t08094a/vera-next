package de.vera.next.support;

import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;

/**
 * Another person whose storing takes long: a transaction that has already changed a document but
 * commits only later. Until then MongoDB refuses every other transaction that changes the same
 * document with a write conflict.
 *
 * <p>The transaction stays open far longer than the pauses of a few quick repetitions, and far
 * shorter than {@link de.vera.next.shared.TransactionRetries} keeps trying, so the result does not
 * depend on the speed of the machine.
 */
public final class SlowConcurrentWriter {

  /** Time the other transaction stays open while the request already runs. */
  private static final Duration OPEN = Duration.ofSeconds(1);

  /** Field the other transaction writes; no part of the application reads it. */
  private static final String FIELD = "slowConcurrentWriter";

  /** Not instantiable. */
  private SlowConcurrentWriter() {}

  /**
   * Runs a request while another transaction has changed a document and is not finished yet.
   *
   * @param <T> the type of the result
   * @param collection the collection of the document
   * @param filter finds the one existing document
   * @param request the request
   * @return the result of the request
   * @throws Exception if the request fails
   */
  public static <T> T during(String collection, Document filter, Callable<T> request)
      throws Exception {
    try (MongoClient client = MongoTestSupport.openAdministratorClientWithUuids();
        ClientSession other = client.startSession();
        ExecutorService pool = Executors.newSingleThreadExecutor()) {
      MongoCollection<Document> documents =
          client.getDatabase(MongoTestSupport.DATABASE).getCollection(collection);
      other.startTransaction();
      long changed =
          documents
              .updateOne(other, filter, new Document("$set", new Document(FIELD, true)))
              .getModifiedCount();
      if (changed != 1) {
        throw new IllegalStateException("no document to change in " + collection);
      }
      Future<T> result = pool.submit(request);
      Thread.sleep(OPEN);
      other.commitTransaction();
      return result.get();
    }
  }
}
