package de.vera.next.mandate.internal;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.zip.InflaterInputStream;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSObjectKey;
import org.apache.pdfbox.cos.COSStream;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdfparser.PDFParser;
import org.jspecify.annotations.Nullable;

/**
 * Parser of PDFBox that limits what it unpacks while reading (030 research R4, plan T-K3).
 *
 * <p>PDFBox unpacks two kinds of streams into memory as soon as it reads a file: cross-reference
 * streams and object streams. A file of 2 MB can claim 2 GB there. PDFBox does not check their
 * declared type, so searching the file for it could be evaded. This parser therefore checks exactly
 * the streams PDFBox is about to unpack: it unpacks them once without keeping the result and stops
 * at the limit. All other streams, such as images and fonts, are never unpacked.
 */
final class BoundedPdfParser extends PDFParser {

  /** Most bytes all cross-reference and object streams of a file may have unpacked. */
  static final int MAX_UNPACKED = 20 * 1024 * 1024;

  /** Size of the buffer for unpacking. */
  private static final int BUFFER = 64 * 1024;

  /** Streams already checked; PDFBox reads several objects from the same stream. */
  private final Set<COSStream> checked = Collections.newSetFromMap(new IdentityHashMap<>());

  private long unpacked;
  private boolean readingCrossReferences;

  /**
   * Creates the parser.
   *
   * @param pdf the file
   * @throws IOException if the file cannot be read
   */
  BoundedPdfParser(byte[] pdf) throws IOException {
    super(new RandomAccessReadBuffer(pdf));
  }

  /**
   * Reads the cross-references; every stream read meanwhile is one of them.
   *
   * @return the trailer
   * @throws IOException if the file is damaged or exceeds the limit
   */
  @Override
  protected COSDictionary retrieveTrailer() throws IOException {
    readingCrossReferences = true;
    try {
      return super.retrieveTrailer();
    } finally {
      readingCrossReferences = false;
    }
  }

  /**
   * Reads a stream; a cross-reference stream is checked, because PDFBox unpacks it next.
   *
   * @param dictionary the dictionary of the stream
   * @return the stream, still packed
   * @throws IOException if the file is damaged or exceeds the limit
   */
  @Override
  protected COSStream parseCOSStream(COSDictionary dictionary) throws IOException {
    COSStream stream = super.parseCOSStream(dictionary);
    if (readingCrossReferences) {
      requireBounded(stream);
    }
    return stream;
  }

  /**
   * Reads an object from an object stream, after checking the stream.
   *
   * @param streamNumber the number of the object stream
   * @param key the wanted object
   * @return the object
   * @throws IOException if the file is damaged or exceeds the limit
   */
  @Override
  protected COSBase parseObjectStreamObject(long streamNumber, COSObjectKey key)
      throws IOException {
    COSBase container = document.getObjectFromPool(getObjectKey(streamNumber, 0)).getObject();
    if (container instanceof COSStream stream) {
      requireBounded(stream);
    }
    return super.parseObjectStreamObject(streamNumber, key);
  }

  /**
   * Unpacks a stream without keeping the result.
   *
   * @param stream the stream PDFBox is about to unpack
   * @throws IOException if it is damaged
   * @throws LetterRejectedException if it uses another filter or exceeds the limit
   */
  private void requireBounded(COSStream stream) throws IOException {
    if (!checked.add(stream)) {
      return;
    }
    COSName filter = onlyFilter(stream.getFilters());
    if (filter == null) {
      return;
    }
    if (!COSName.FLATE_DECODE.equals(filter) && !COSName.FLATE_DECODE_ABBREVIATION.equals(filter)) {
      throw new LetterRejectedException("UNREADABLE");
    }
    byte[] buffer = new byte[BUFFER];
    try (InputStream content = new InflaterInputStream(stream.createRawInputStream())) {
      for (int read = content.read(buffer); read >= 0; read = content.read(buffer)) {
        unpacked += read;
        if (unpacked > MAX_UNPACKED) {
          throw new LetterRejectedException("UNREADABLE");
        }
      }
    }
  }

  /**
   * The only filter of a stream.
   *
   * @param filters the filters as in the file
   * @return the filter, or null without one
   * @throws LetterRejectedException for several filters: each could multiply the size
   */
  private static @Nullable COSName onlyFilter(@Nullable COSBase filters) {
    if (filters instanceof COSArray list) {
      if (list.size() > 1) {
        throw new LetterRejectedException("UNREADABLE");
      }
      return list.size() == 0 ? null : onlyFilter(list.getObject(0));
    }
    if (filters == null) {
      return null;
    }
    if (filters instanceof COSName name) {
      return name;
    }
    throw new LetterRejectedException("UNREADABLE");
  }
}
