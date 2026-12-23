package de.vera.next.mandate.internal.legacy;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Reads tables of a SQLite database in memory, only what the import of the old system needs (024
 * FR-004, research R2): header, schema, table B-trees with interior and leaf pages, records and
 * overflow pages. Indexes, free lists and writing are not supported.
 *
 * <p>Every page number is checked against the file, every page is visited at most once per table
 * (cycles), the depth of a tree and the number of rows are limited and every length is checked
 * against its page. Any violation ends with {@link LegacyFileUnreadableException}, never with an
 * endless loop or an exhausted memory (threat T-A3).
 */
public final class SqliteReader {

  /** Largest database: the largest file of the old system in a package (024 FR-012). */
  public static final int MAX_BYTES = 2 * 1024 * 1024;

  /** Deepest tree; SQLite itself stops at 20. */
  static final int MAX_DEPTH = 20;

  /** Most rows of one table. */
  static final int MAX_ROWS = 10_000;

  private static final int HEADER_SIZE = 100;
  private static final int OFFSET_PAGE_SIZE = 16;
  private static final int OFFSET_RESERVED = 20;
  private static final int OFFSET_ENCODING = 56;
  private static final int PAGE_SIZE_65536 = 65_536;
  private static final int SMALLEST_PAGE = 512;
  private static final int SMALLEST_USABLE = 480;
  private static final int OFFSET_CELL_COUNT = 3;
  private static final int OFFSET_RIGHT_CHILD = 8;
  private static final int INTERIOR_HEADER = 12;
  private static final int LEAF_HEADER = 8;
  private static final int CHILD_POINTER = 4;
  private static final int OVERFLOW_POINTER = 4;
  private static final int MAX_LOCAL_RESERVE = 35;
  private static final int MIN_LOCAL_RESERVE = 12;
  private static final int MIN_LOCAL_FACTOR = 32;
  private static final int MIN_LOCAL_DIVISOR = 255;
  private static final int MIN_LOCAL_OFFSET = 23;
  private static final int SERIAL_NULL = 0;
  private static final int SERIAL_FLOAT = 7;
  private static final int SERIAL_ZERO = 8;
  private static final int SERIAL_ONE = 9;
  private static final int SERIAL_LAST_INTEGER = 6;
  private static final int SERIAL_BLOB = 12;
  private static final int SERIAL_TEXT = 13;
  private static final int BYTE = 8;
  private static final int BYTE_MASK = 0xFF;
  private static final int VARINT_MAX = 9;
  private static final int VARINT_BITS = 7;
  private static final int VARINT_MASK = 0x7F;
  private static final int VARINT_MORE = 0x80;
  private static final int LONG_BYTES = 8;
  private static final int LONGEST_NUMBER = 18;

  /** Bytes of the integer serial types 1 to 6. */
  private static final int[] INTEGER_LENGTHS = {0, 1, 2, 3, 4, 6, 8};

  private static final int LEAF_TABLE = 0x0D;
  private static final int INTERIOR_TABLE = 0x05;
  private static final int UTF_8 = 1;

  private final byte[] data;
  private final int pageSize;
  private final int usableSize;
  private final int pageCount;
  private final Map<String, Table> schema = new HashMap<>();

  /**
   * Reads header and schema.
   *
   * @param data the database in plain text; not copied and not changed
   * @throws LegacyFileUnreadableException if header or schema are damaged or the text encoding is
   *     not UTF-8
   */
  public SqliteReader(byte[] data) {
    if (data.length < HEADER_SIZE || data.length > MAX_BYTES) {
      throw new LegacyFileUnreadableException();
    }
    this.data = data;
    int size = u16(OFFSET_PAGE_SIZE);
    this.pageSize = size == 1 ? PAGE_SIZE_65536 : size;
    if (pageSize < SMALLEST_PAGE
        || Integer.bitCount(pageSize) != 1
        || data.length % pageSize != 0) {
      throw new LegacyFileUnreadableException();
    }
    this.usableSize = pageSize - (data[OFFSET_RESERVED] & BYTE_MASK);
    if (usableSize < SMALLEST_USABLE) {
      throw new LegacyFileUnreadableException();
    }
    this.pageCount = data.length / pageSize;
    if (u32(OFFSET_ENCODING) != UTF_8) {
      throw new LegacyFileUnreadableException();
    }
    for (Row row : rows(1, List.of("type", "name", "tbl_name", "rootpage", "sql"))) {
      if ("table".equals(row.text("type"))) {
        String name = row.text("name");
        Long root = row.integer("rootpage");
        String sql = row.text("sql");
        if (name != null && root != null && sql != null) {
          schema.put(name, new Table(page(root), columns(sql)));
        }
      }
    }
  }

  /**
   * Reads all rows of a table.
   *
   * @param name the name of the table
   * @return the rows in the order of their row IDs
   * @throws LegacyFileUnreadableException if the table is missing or damaged
   */
  public List<Row> table(String name) {
    Table table = schema.get(name);
    if (table == null) {
      throw new LegacyFileUnreadableException();
    }
    return rows(table.root(), table.columns());
  }

  /**
   * Walks the B-tree of a table and decodes its records.
   *
   * @param root the root page
   * @param columns names of the columns
   * @return the rows
   */
  private List<Row> rows(int root, List<String> columns) {
    BitSet visited = new BitSet(pageCount + 1);
    List<Row> rows = new ArrayList<>();
    Deque<int[]> pending = new ArrayDeque<>();
    pending.push(new int[] {root, 0});
    while (!pending.isEmpty()) {
      int[] next = pending.pop();
      int page = next[0];
      int depth = next[1];
      if (depth > MAX_DEPTH) {
        throw new LegacyFileUnreadableException();
      }
      visit(visited, page);
      int base = (page - 1) * pageSize;
      int header = base + (page == 1 ? HEADER_SIZE : 0);
      int type = data[header] & BYTE_MASK;
      int cells = u16(header + OFFSET_CELL_COUNT);
      int headerLength = type == INTERIOR_TABLE ? INTERIOR_HEADER : LEAF_HEADER;
      int pointers = header + headerLength;
      if ((type != LEAF_TABLE && type != INTERIOR_TABLE)
          || pointers + 2L * cells > base + usableSize) {
        throw new LegacyFileUnreadableException();
      }
      if (type == INTERIOR_TABLE) {
        // Right child last, so the children are visited in order of their row IDs.
        pending.push(new int[] {page(u32(header + OFFSET_RIGHT_CHILD)), depth + 1});
        for (int cell = cells - 1; cell >= 0; cell--) {
          int offset = cellOffset(base, pointers, cell, CHILD_POINTER);
          pending.push(new int[] {page(u32(offset)), depth + 1});
        }
      } else {
        for (int cell = 0; cell < cells; cell++) {
          if (rows.size() >= MAX_ROWS) {
            throw new LegacyFileUnreadableException();
          }
          rows.add(record(cellOffset(base, pointers, cell, 2), base, visited, columns));
        }
      }
    }
    return rows;
  }

  /**
   * Reads the offset of a cell and checks it against the page.
   *
   * @param base start of the page
   * @param pointers start of the cell pointer array
   * @param cell index of the cell
   * @param minimum smallest size of the cell
   * @return the offset of the cell in the file
   */
  private int cellOffset(int base, int pointers, int cell, int minimum) {
    int offset = base + u16(pointers + 2 * cell);
    if (offset < pointers || offset + minimum > base + usableSize) {
      throw new LegacyFileUnreadableException();
    }
    return offset;
  }

  /**
   * Decodes the record of a leaf cell, with its overflow pages.
   *
   * @param offset start of the cell
   * @param base start of the page
   * @param visited pages visited in this table
   * @param columns names of the columns
   * @return the row
   */
  private Row record(int offset, int base, BitSet visited, List<String> columns) {
    int end = base + usableSize;
    long[] size = varint(offset, end);
    long[] rowId = varint(offset + (int) size[1], end);
    long payloadSize = size[0];
    if (payloadSize < 0 || payloadSize > MAX_BYTES) {
      throw new LegacyFileUnreadableException();
    }
    int start = offset + (int) size[1] + (int) rowId[1];
    int local = localSize((int) payloadSize);
    if ((long) start + local + (local < payloadSize ? OVERFLOW_POINTER : 0) > end) {
      throw new LegacyFileUnreadableException();
    }
    byte[] payload = new byte[(int) payloadSize];
    System.arraycopy(data, start, payload, 0, local);
    int filled = local;
    if (filled < payloadSize) {
      int overflow = page(u32(start + local));
      while (true) {
        visit(visited, overflow);
        int pageBase = (overflow - 1) * pageSize;
        int chunk = Math.min(usableSize - OVERFLOW_POINTER, payload.length - filled);
        System.arraycopy(data, pageBase + OVERFLOW_POINTER, payload, filled, chunk);
        filled += chunk;
        if (filled == payload.length) {
          break;
        }
        overflow = page(u32(pageBase));
      }
    }
    return new Row(columns, values(payload));
  }

  /**
   * The part of a payload on the leaf page (SQLite file format, section 1.6).
   *
   * @param payloadSize the whole payload
   * @return bytes on the page
   */
  private int localSize(int payloadSize) {
    int maxLocal = usableSize - MAX_LOCAL_RESERVE;
    if (payloadSize <= maxLocal) {
      return payloadSize;
    }
    int minLocal =
        ((usableSize - MIN_LOCAL_RESERVE) * MIN_LOCAL_FACTOR / MIN_LOCAL_DIVISOR)
            - MIN_LOCAL_OFFSET;
    int local = minLocal + ((payloadSize - minLocal) % (usableSize - OVERFLOW_POINTER));
    return local <= maxLocal ? local : minLocal;
  }

  /**
   * Decodes the values of a record.
   *
   * @param payload the whole payload
   * @return the values: {@code null}, {@link Long}, {@link Double}, {@link String} or byte array
   */
  private static List<@Nullable Object> values(byte[] payload) {
    long[] headerSize = varint(payload, 0, payload.length);
    if (headerSize[0] > payload.length || headerSize[0] < headerSize[1]) {
      throw new LegacyFileUnreadableException();
    }
    int header = (int) headerSize[1];
    int body = (int) headerSize[0];
    List<@Nullable Object> values = new ArrayList<>();
    while (header < headerSize[0]) {
      long[] type = varint(payload, header, (int) headerSize[0]);
      header += (int) type[1];
      long serial = type[0];
      int length = length(serial);
      if ((long) body + length > payload.length) {
        throw new LegacyFileUnreadableException();
      }
      values.add(value(payload, body, serial, length));
      body += length;
    }
    return values;
  }

  /**
   * The length of a value of a serial type.
   *
   * @param serial the serial type
   * @return its length in bytes
   */
  private static int length(long serial) {
    if (serial >= SERIAL_BLOB) {
      long length = (serial - (serial % 2 == 0 ? SERIAL_BLOB : SERIAL_TEXT)) / 2;
      if (length > MAX_BYTES) {
        throw new LegacyFileUnreadableException();
      }
      return (int) length;
    }
    if (serial == SERIAL_FLOAT) {
      return LONG_BYTES;
    }
    if (serial == SERIAL_ZERO || serial == SERIAL_ONE) {
      return 0;
    }
    if (serial < 0 || serial > SERIAL_LAST_INTEGER) {
      throw new LegacyFileUnreadableException();
    }
    return INTEGER_LENGTHS[(int) serial];
  }

  /**
   * Decodes one value.
   *
   * @param payload the payload
   * @param offset start of the value
   * @param serial its serial type
   * @param length its length
   * @return the value
   */
  private static @Nullable Object value(byte[] payload, int offset, long serial, int length) {
    if (serial == SERIAL_NULL) {
      return null;
    }
    if (serial == SERIAL_ZERO || serial == SERIAL_ONE) {
      return serial - SERIAL_ZERO;
    }
    if (serial == SERIAL_FLOAT) {
      return Double.longBitsToDouble(signed(payload, offset, LONG_BYTES));
    }
    if (serial <= SERIAL_LAST_INTEGER) {
      return signed(payload, offset, length);
    }
    if (serial % 2 == 0) {
      byte[] blob = new byte[length];
      System.arraycopy(payload, offset, blob, 0, length);
      return blob;
    }
    CharsetDecoder decoder =
        StandardCharsets.UTF_8
            .newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT);
    try {
      return decoder.decode(ByteBuffer.wrap(payload, offset, length)).toString();
    } catch (CharacterCodingException e) {
      throw new LegacyFileUnreadableException();
    }
  }

  /**
   * A big-endian signed integer.
   *
   * @param bytes the bytes
   * @param offset its start
   * @param length 1 to 8 bytes
   * @return the value
   */
  private static long signed(byte[] bytes, int offset, int length) {
    long value = bytes[offset];
    for (int i = 1; i < length; i++) {
      value = (value << BYTE) | (bytes[offset + i] & BYTE_MASK);
    }
    return value;
  }

  /**
   * Marks a page as visited.
   *
   * @param visited pages visited in this table
   * @param page the page
   * @throws LegacyFileUnreadableException if the page was visited before (cycle)
   */
  private static void visit(BitSet visited, int page) {
    if (visited.get(page)) {
      throw new LegacyFileUnreadableException();
    }
    visited.set(page);
  }

  /**
   * Checks a page number.
   *
   * @param number the number read from the file
   * @return the number
   */
  private int page(long number) {
    if (number < 1 || number > pageCount) {
      throw new LegacyFileUnreadableException();
    }
    return (int) number;
  }

  /**
   * A varint of the file.
   *
   * @param offset its start
   * @param end first byte after the allowed range
   * @return value and length
   */
  private long[] varint(int offset, int end) {
    return varint(data, offset, end);
  }

  /**
   * A varint of up to nine bytes.
   *
   * @param bytes the bytes
   * @param offset its start
   * @param end first byte after the allowed range
   * @return value and length
   */
  private static long[] varint(byte[] bytes, int offset, int end) {
    long value = 0;
    for (int i = 0; i < VARINT_MAX; i++) {
      if (offset + i >= end) {
        throw new LegacyFileUnreadableException();
      }
      int b = bytes[offset + i] & BYTE_MASK;
      if (i == VARINT_MAX - 1) {
        return new long[] {(value << BYTE) | b, VARINT_MAX};
      }
      value = (value << VARINT_BITS) | (b & VARINT_MASK);
      if ((b & VARINT_MORE) == 0) {
        return new long[] {value, i + 1L};
      }
    }
    throw new LegacyFileUnreadableException();
  }

  /**
   * An unsigned big-endian 16-bit number of the file.
   *
   * @param offset its start
   * @return the number
   */
  private int u16(int offset) {
    if (offset < 0 || offset + Short.BYTES > data.length) {
      throw new LegacyFileUnreadableException();
    }
    return Short.toUnsignedInt(ByteBuffer.wrap(data, offset, Short.BYTES).getShort());
  }

  /**
   * An unsigned big-endian 32-bit number of the file.
   *
   * @param offset its start
   * @return the number
   */
  private long u32(int offset) {
    if (offset < 0 || offset + Integer.BYTES > data.length) {
      throw new LegacyFileUnreadableException();
    }
    return Integer.toUnsignedLong(ByteBuffer.wrap(data, offset, Integer.BYTES).getInt());
  }

  /**
   * The column names of a {@code CREATE TABLE} statement: the first word of each definition at the
   * top level, without quotes; constraints such as {@code PRIMARY KEY (…)} are skipped.
   *
   * @param sql the statement
   * @return the names in order
   */
  static List<String> columns(String sql) {
    int open = sql.indexOf('(');
    int close = sql.lastIndexOf(')');
    if (open < 0 || close <= open) {
      throw new LegacyFileUnreadableException();
    }
    List<String> names = new ArrayList<>();
    int depth = 0;
    int start = open + 1;
    for (int i = open + 1; i <= close; i++) {
      char c = sql.charAt(i);
      if (c == '(') {
        depth++;
      } else if (c == ')' && depth > 0) {
        depth--;
      } else if ((c == ',' && depth == 0) || i == close) {
        String name = firstWord(sql.substring(start, i).trim());
        String upper = name.toUpperCase(Locale.ROOT);
        if (!name.isEmpty()
            && !List.of("PRIMARY", "UNIQUE", "CHECK", "FOREIGN", "CONSTRAINT").contains(upper)) {
          names.add(name);
        }
        start = i + 1;
      }
    }
    return List.copyOf(names);
  }

  /**
   * The first word of a column definition without its quotes.
   *
   * @param definition the definition
   * @return the name
   */
  private static String firstWord(String definition) {
    if (definition.isEmpty()) {
      return "";
    }
    char first = definition.charAt(0);
    char closing =
        switch (first) {
          case '"', '\'', '`' -> first;
          case '[' -> ']';
          default -> ' ';
        };
    if (closing != ' ') {
      int end = definition.indexOf(closing, 1);
      return end < 0 ? definition.substring(1) : definition.substring(1, end);
    }
    int end = 0;
    while (end < definition.length() && !Character.isWhitespace(definition.charAt(end))) {
      end++;
    }
    return definition.substring(0, end);
  }

  /**
   * A table of the schema.
   *
   * @param root its root page
   * @param columns names of its columns
   */
  private record Table(int root, List<String> columns) {}

  /** A row of a table; values by column name. */
  public static final class Row {

    private final Map<String, @Nullable Object> values = new HashMap<>();

    /**
     * Creates the row. Records with fewer values than columns (columns added later) have {@code
     * null} in the missing ones.
     *
     * @param columns names of the columns
     * @param record values of the record
     */
    Row(List<String> columns, List<@Nullable Object> record) {
      for (int i = 0; i < columns.size(); i++) {
        values.put(columns.get(i), i < record.size() ? record.get(i) : null);
      }
    }

    /**
     * A value as text: texts as stored, numbers without exponent, nothing else.
     *
     * @param column the column
     * @return the text, or {@code null} for NULL, a blob or an unknown column
     */
    public @Nullable String text(String column) {
      Object value = values.get(column);
      if (value instanceof String text) {
        return text;
      }
      if (value instanceof Long number) {
        return Long.toString(number);
      }
      if (value instanceof Double number) {
        return java.math.BigDecimal.valueOf(number).stripTrailingZeros().toPlainString();
      }
      return null;
    }

    /**
     * A value as whole number: integers as stored, texts of digits.
     *
     * @param column the column
     * @return the number, or {@code null} if it is none
     */
    public @Nullable Long integer(String column) {
      Object value = values.get(column);
      if (value instanceof Long number) {
        return number;
      }
      if (value instanceof Double number && number == Math.rint(number)) {
        return number.longValue();
      }
      if (value instanceof String text
          && !text.isEmpty()
          && text.length() <= LONGEST_NUMBER
          && text.chars().allMatch(Character::isDigit)) {
        return Long.parseLong(text);
      }
      return null;
    }
  }
}
