package de.vera.next.mandate.internal;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSDocument;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSObjectKey;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.jspecify.annotations.Nullable;

/**
 * Checks a PDF letter by its content (030 FR-010, FR-012; research R4; plan T-K2, T-K3).
 *
 * <p>Accepted are readable files without password, with 1 to 20 pages and without scripts, embedded
 * files, forms with scripts, media or automatic actions. Links to web pages and a start view stay
 * allowed, because scanners set them; without a click only the start view may run. The file itself
 * is never changed. Whatever cannot be read completely is rejected.
 *
 * <p>Assumption: the file is only ever delivered as download to the person who uploaded it (030
 * FR-021), so the check protects the server and this person; it is no virus scanner (risk R-25).
 */
final class PdfLetterCheck {

  /** Most pages of a letter (030 FR-010). */
  static final int MAX_PAGES = 20;

  /** Most objects of a file. */
  static final int MAX_OBJECTS = 50_000;

  /** Beginning of every PDF. */
  private static final byte[] SIGNATURE = "%PDF-".getBytes(StandardCharsets.US_ASCII);

  /** Name of object streams, which the repair mode of PDFBox searches as text. */
  private static final String OBJECT_STREAM = "/ObjStm";

  /** Keys that introduce active or embedded content. */
  private static final Set<String> FORBIDDEN_KEYS =
      Set.of(
          "JS",
          "JavaScript",
          "AA",
          "EmbeddedFiles",
          "EF",
          "XFA",
          "RichMedia",
          "RichMediaContent",
          "RichMediaSettings");

  /** Key of the actions that follow an action. */
  private static final COSName NEXT = COSName.getPDFName("Next");

  /** Keys whose value is an action that runs after a click. */
  private static final List<COSName> CLICK_KEYS = List.of(COSName.A, NEXT);

  /** The only action that may run by itself when the file is opened: the start view. */
  private static final Set<String> START_ACTIONS = Set.of("GoTo");

  /** The actions that only navigate or open a web page after a click. */
  private static final Set<String> ALLOWED_ACTIONS = Set.of("GoTo", "Named", "URI");

  /** Actions rejected wherever they stand, also in objects nothing refers to. */
  private static final Set<String> FORBIDDEN_ACTIONS =
      Set.of(
          "JavaScript",
          "Launch",
          "GoToR",
          "GoToE",
          "SubmitForm",
          "ImportData",
          "Rendition",
          "RichMediaExecute");

  /** Annotations with embedded files or media. */
  private static final Set<String> FORBIDDEN_ANNOTATIONS =
      Set.of("FileAttachment", "RichMedia", "Movie", "Sound", "Screen", "3D");

  /** Utility class. */
  private PdfLetterCheck() {}

  /**
   * Whether the bytes begin like a PDF.
   *
   * @param upload the bytes
   * @return true if so
   */
  static boolean looksLikePdf(byte[] upload) {
    return Arrays.equals(
        upload, 0, Math.min(upload.length, SIGNATURE.length), SIGNATURE, 0, SIGNATURE.length);
  }

  /**
   * Checks a PDF.
   *
   * @param pdf the bytes
   * @throws LetterRejectedException {@code FORMAT}, {@code PASSWORD}, {@code PAGES}, {@code
   *     ACTIVE_CONTENT} or {@code UNREADABLE}
   */
  static void require(byte[] pdf) {
    if (!looksLikePdf(pdf)) {
      throw new LetterRejectedException("FORMAT");
    }
    try {
      requireContent(pdf);
    } catch (InvalidPasswordException protectedFile) {
      throw new LetterRejectedException("PASSWORD");
    } catch (LetterRejectedException rejected) {
      throw rejected;
    } catch (IOException | RuntimeException unreadable) {
      // PDFBox reports damaged files also with unchecked exceptions; the cause may quote content.
      throw new LetterRejectedException("UNREADABLE");
    }
  }

  /**
   * Checks the content. Some scanners write slightly damaged files, so a second attempt repairs
   * them, but not with object streams: the repair of PDFBox would unpack those without limit.
   *
   * @param pdf the bytes
   * @throws IOException if the file is damaged
   */
  private static void requireContent(byte[] pdf) throws IOException {
    try {
      requireContent(pdf, false);
    } catch (InvalidPasswordException protectedFile) {
      throw protectedFile;
    } catch (IOException damaged) {
      if (new String(pdf, StandardCharsets.ISO_8859_1).contains(OBJECT_STREAM)) {
        throw damaged;
      }
      requireContent(pdf, true);
    }
  }

  /**
   * Checks the content in one attempt.
   *
   * @param pdf the bytes
   * @param repair whether PDFBox repairs a damaged file
   * @throws IOException if the file is damaged
   */
  private static void requireContent(byte[] pdf, boolean repair) throws IOException {
    try (PDDocument document = new BoundedPdfParser(pdf).parse(repair)) {
      if (document.isEncrypted()) {
        throw new LetterRejectedException("PASSWORD");
      }
      requireInactive(document.getDocument());
      requirePages(document);
    }
  }

  /**
   * Walks through all objects, also those nothing refers to.
   *
   * @param document the document
   * @throws IOException if an object cannot be read
   * @throws LetterRejectedException if one is active or there are too many
   */
  private static void requireInactive(COSDocument document) throws IOException {
    Set<COSObjectKey> keys = document.getXrefTable().keySet();
    if (keys.size() > MAX_OBJECTS) {
      throw new LetterRejectedException("UNREADABLE");
    }
    Deque<COSBase> open = new ArrayDeque<>();
    Deque<COSBase> automatic = new ArrayDeque<>();
    add(open, document.getTrailer());
    for (COSObjectKey key : new ArrayList<>(keys)) {
      add(open, readable(document, key));
      while (!open.isEmpty()) {
        COSBase next = open.pop();
        if (next instanceof COSDictionary dictionary) {
          requireInactive(dictionary);
          add(automatic, dictionary.getDictionaryObject(COSName.OPEN_ACTION));
          dictionary.entrySet().stream().map(Map.Entry::getValue).forEach(v -> add(open, v));
        } else if (next instanceof COSArray array) {
          array.forEach(value -> add(open, value));
        }
      }
    }
    requireOnlyStartView(automatic);
  }

  /**
   * Reads an object. PDFBox only logs an object it cannot read and answers null; it would go
   * unchecked, while a tolerant viewer may repair it and run its script. A file may contain the
   * empty object {@code null}, which PDFBox answers as an own value.
   *
   * @param document the document
   * @param key the key of the object
   * @return the object
   * @throws IOException if it cannot be read
   */
  private static COSBase readable(COSDocument document, COSObjectKey key) throws IOException {
    COSBase object = document.getObjectFromPool(key).getObject();
    if (object == null) {
      throw new IOException("Unreadable object");
    }
    return object;
  }

  /**
   * Checks what runs by itself when the file is opened: only the start view, neither a web page nor
   * printing. Every value is visited once, however often the actions refer to each other.
   *
   * @param automatic the values of {@code OpenAction}
   * @throws LetterRejectedException {@code ACTIVE_CONTENT} for any other action
   */
  private static void requireOnlyStartView(Deque<COSBase> automatic) {
    Set<COSBase> visited = Collections.newSetFromMap(new IdentityHashMap<>());
    while (!automatic.isEmpty()) {
      COSBase value = automatic.pop();
      if (!visited.add(value)) {
        continue;
      }
      if (singleOtherAction(value, START_ACTIONS)) {
        throw new LetterRejectedException("ACTIVE_CONTENT");
      }
      if (value instanceof COSArray list) {
        IntStream.range(0, list.size()).mapToObj(list::getObject).forEach(v -> add(automatic, v));
      } else if (value instanceof COSDictionary action && action.containsKey(COSName.S)) {
        add(automatic, action.getDictionaryObject(NEXT));
      }
    }
  }

  /**
   * Remembers a value to walk through. References are left out: their objects are in the list of
   * all objects.
   *
   * @param open the values to walk through
   * @param value the value, or null
   */
  private static void add(Deque<COSBase> open, @Nullable COSBase value) {
    if (value instanceof COSDictionary || value instanceof COSArray) {
      open.push(value);
    }
  }

  /**
   * Checks one dictionary.
   *
   * @param dictionary the dictionary
   * @throws LetterRejectedException {@code ACTIVE_CONTENT} if it is active
   */
  private static void requireInactive(COSDictionary dictionary) {
    boolean active =
        dictionary.keySet().stream().map(COSName::getName).anyMatch(FORBIDDEN_KEYS::contains)
            || named(dictionary, COSName.S, FORBIDDEN_ACTIONS)
            || named(dictionary, COSName.SUBTYPE, FORBIDDEN_ANNOTATIONS)
            || CLICK_KEYS.stream()
                .map(dictionary::getDictionaryObject)
                .anyMatch(PdfLetterCheck::otherAction);
    if (active) {
      throw new LetterRejectedException("ACTIVE_CONTENT");
    }
  }

  /**
   * Whether a value is or contains an action that is not allowed. {@code Next} may list several
   * actions. An outline item also uses {@code Next}, but has no action type.
   *
   * @param value the value
   * @return true if so
   */
  private static boolean otherAction(@Nullable COSBase value) {
    if (value instanceof COSArray list) {
      return IntStream.range(0, list.size())
          .mapToObj(list::getObject)
          .anyMatch(single -> singleOtherAction(single, ALLOWED_ACTIONS));
    }
    return singleOtherAction(value, ALLOWED_ACTIONS);
  }

  /**
   * Whether a value is one action that is not allowed.
   *
   * @param value the value
   * @param allowed the allowed actions
   * @return true if so
   */
  private static boolean singleOtherAction(@Nullable COSBase value, Set<String> allowed) {
    return value instanceof COSDictionary action
        && action.getDictionaryObject(COSName.S) instanceof COSName type
        && !allowed.contains(type.getName());
  }

  /**
   * Whether a name in a dictionary is one of the given.
   *
   * @param dictionary the dictionary
   * @param key the key
   * @param names the names
   * @return true if so
   */
  private static boolean named(COSDictionary dictionary, COSName key, Set<String> names) {
    return dictionary.getDictionaryObject(key) instanceof COSName name
        && names.contains(name.getName());
  }

  /**
   * Counts the pages in the page tree instead of trusting its declared number.
   *
   * @param document the document
   * @throws LetterRejectedException {@code PAGES} for none or more than 20 pages
   */
  private static void requirePages(PDDocument document) {
    COSDictionary root = document.getDocumentCatalog().getCOSObject();
    Deque<COSBase> open = new ArrayDeque<>();
    add(open, root.getDictionaryObject(COSName.PAGES));
    int pages = 0;
    int visited = 0;
    while (!open.isEmpty()) {
      visited++;
      if (visited > MAX_OBJECTS) {
        throw new LetterRejectedException("UNREADABLE");
      }
      if (open.pop() instanceof COSDictionary node) {
        if (node.getDictionaryObject(COSName.KIDS) instanceof COSArray kids) {
          if (kids.size() > MAX_OBJECTS) {
            throw new LetterRejectedException("PAGES");
          }
          for (int i = 0; i < kids.size(); i++) {
            add(open, kids.getObject(i));
          }
        } else if (!COSName.PAGES.equals(node.getDictionaryObject(COSName.TYPE))) {
          pages++;
        }
      }
      if (pages > MAX_PAGES) {
        throw new LetterRejectedException("PAGES");
      }
    }
    if (pages == 0) {
      throw new LetterRejectedException("PAGES");
    }
  }
}
