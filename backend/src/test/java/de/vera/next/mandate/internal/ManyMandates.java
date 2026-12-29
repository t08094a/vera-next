package de.vera.next.mandate.internal;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.WrappedDataKey;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.IntFunction;
import org.bson.Document;
import org.bson.types.Binary;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Copies a stored mandate many times with artificial positions, for load tests. */
public final class ManyMandates {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Not instantiable. */
  private ManyMandates() {}

  /**
   * Copies a mandate; every copy has its own key, number and positions.
   *
   * @param protector the encryption
   * @param stored a stored mandate with at least one position
   * @param copies the number of copies
   * @param positions the number of positions of each copy
   * @param title the title of the position with a running number over all copies
   * @return the documents
   */
  public static List<Document> copies(
      DataProtector protector,
      Document stored,
      int copies,
      int positions,
      IntFunction<String> title) {
    ContentProtection protection = new ContentProtection(protector);
    ObjectNode raw =
        (ObjectNode) JSON.readTree(protection.decryptRaw(MandateDocument.fromBson(stored)));
    ArrayNode list = (ArrayNode) raw.path("content").path("positions");
    ObjectNode pattern = (ObjectNode) list.get(0).deepCopy();
    List<Document> documents = new ArrayList<>();
    for (int copy = 0; copy < copies; copy++) {
      String id = String.format("load%018d", copy);
      list.removeAll();
      for (int i = 0; i < positions; i++) {
        int number = copy * positions + i;
        list.add(
            pattern
                .deepCopy()
                .put("id", String.format("position%014d", number))
                .put("title", title.apply(number)));
      }
      WrappedDataKey key = protector.newDataKey();
      documents.add(
          new Document(stored)
              .append("_id", id)
              .append("mandateNumber", 50_000 + copy)
              .append("creationRequestId", UUID.randomUUID())
              .append("dataKey", new Binary(key.bytes()))
              .append(
                  "content",
                  new Binary(protection.encryptRaw(JSON.writeValueAsBytes(raw), key, id))));
    }
    return documents;
  }
}
