package de.vera.next.organisation.internal.logo;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.parser.LoaderContext;
import com.github.weisj.jsvg.parser.SVGLoader;
import com.github.weisj.jsvg.parser.resources.ResourcePolicy;
import com.github.weisj.jsvg.view.ViewBox;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.jspecify.annotations.Nullable;

/**
 * Checks an SVG against a positive list before anything else reads it (022 FR-003, FR-006, research
 * R2, R4; threats T-L1 to T-L4).
 *
 * <p>Assumptions: the file is UTF-8; StAX reads it without document type and without entities, so
 * XXE and entity expansion cannot happen. Accepted are drawing elements, groups, definitions,
 * symbols with internal references, gradients, patterns, masks, clips, title, description, style
 * without external references, embedded PNG images that pass the PNG check, and metadata or
 * Inkscape/Sodipodi data, which is not shown. Everything else is refused, nothing is repaired. Only
 * afterwards JSVG loads the file, without external resources, and draws it once as proof that it
 * can be read.
 */
final class SvgLogoCheck {

  /** Namespace of SVG. */
  private static final String SVG = "http://www.w3.org/2000/svg";

  /** Namespace of HTML, never accepted. */
  private static final String XHTML = "http://www.w3.org/1999/xhtml";

  /** At most one embedded image, so that a check cannot decode many large images (review 022). */
  private static final int MAX_IMAGES = 1;

  /** Namespace of XLink, for {@code xlink:href}. */
  private static final String XLINK = "http://www.w3.org/1999/xlink";

  /** Namespaces of editor data that is not shown (Inkscape, Sodipodi). */
  private static final Set<String> EDITOR =
      Set.of(
          "http://www.inkscape.org/namespaces/inkscape",
          "http://sodipodi.sourceforge.net/DTD/sodipodi-0.dtd");

  /** Accepted SVG elements (FR-003). */
  private static final Set<String> ELEMENTS =
      Set.of(
          "svg",
          "g",
          "defs",
          "symbol",
          "use",
          "path",
          "rect",
          "circle",
          "ellipse",
          "line",
          "polyline",
          "polygon",
          "linearGradient",
          "radialGradient",
          "stop",
          "pattern",
          "mask",
          "clipPath",
          "title",
          "desc",
          "style",
          "image");

  /** Text elements, refused with their own code (Jochen 2026-12-22). */
  private static final Set<String> TEXT = Set.of("text", "tspan", "textPath");

  /** The only accepted embedded image. */
  private static final String PNG_DATA = "data:image/png;base64,";

  /** A reference inside style or presentation attributes. */
  private static final Pattern URL = Pattern.compile("url\\(\\s*['\"]?\\s*([^)'\"\\s]*)");

  /** A length in pixels: a number with optional {@code px}. */
  private static final Pattern PIXELS =
      Pattern.compile("\\s*([0-9]*\\.?[0-9]+(?:[eE][+-]?[0-9]+)?)\\s*(px)?\\s*");

  /** A number of a view box. */
  private static final Pattern NUMBER =
      Pattern.compile("[+-]?[0-9]*\\.?[0-9]+(?:[eE][+-]?[0-9]+)?");

  /** Numbers of a view box: x, y, width, height. */
  private static final int VIEW_BOX_NUMBERS = 4;

  /** Position of the width in a view box. */
  private static final int VIEW_BOX_WIDTH = 2;

  /** Position of the height in a view box. */
  private static final int VIEW_BOX_HEIGHT = 3;

  /** Byte order mark of UTF-8. */
  private static final byte[] BYTE_ORDER_MARK = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

  /** Side of the proof drawing. */
  private static final int PROOF_SIDE = 64;

  /** Base address of the logo; nothing is resolved against it. */
  private static final URI NO_BASE = URI.create("urn:vera:logo");

  /** Utility class. */
  private SvgLogoCheck() {}

  /**
   * Checks an SVG.
   *
   * @param upload the bytes
   * @return the unchanged SVG with its size
   * @throws LogoRejectedException with the reason
   */
  static CheckedImage check(byte[] upload) {
    String text = utf8(upload);
    Size size = scan(text);
    prove(upload);
    return new CheckedImage(upload, size.width(), size.height());
  }

  /**
   * Whether the bytes start like an XML document (after an optional byte order mark and blanks).
   *
   * @param bytes the bytes
   * @return {@code true} if they may be an SVG
   */
  static boolean looksLikeXml(byte[] bytes) {
    int start = startsWith(bytes, BYTE_ORDER_MARK) ? BYTE_ORDER_MARK.length : 0;
    while (start < bytes.length && Character.isWhitespace(bytes[start])) {
      start++;
    }
    return start < bytes.length && bytes[start] == '<';
  }

  /**
   * Whether the bytes start with the prefix.
   *
   * @param bytes the bytes
   * @param prefix the prefix
   * @return {@code true} if so
   */
  private static boolean startsWith(byte[] bytes, byte[] prefix) {
    if (bytes.length < prefix.length) {
      return false;
    }
    for (int i = 0; i < prefix.length; i++) {
      if (bytes[i] != prefix[i]) {
        return false;
      }
    }
    return true;
  }

  /**
   * Decodes the bytes strictly as UTF-8.
   *
   * @param upload the bytes
   * @return the text
   */
  private static String utf8(byte[] upload) {
    try {
      return StandardCharsets.UTF_8
          .newDecoder()
          .onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT)
          .decode(ByteBuffer.wrap(upload))
          .toString();
    } catch (CharacterCodingException malformed) {
      throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
    }
  }

  /**
   * Reads the whole document and checks every event.
   *
   * @param text the document
   * @return the size of the root element
   */
  private static Size scan(String text) {
    XMLInputFactory factory = XMLInputFactory.newFactory();
    factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
    factory.setProperty(XMLInputFactory.IS_REPLACING_ENTITY_REFERENCES, false);
    factory.setProperty(XMLInputFactory.IS_NAMESPACE_AWARE, true);
    XMLStreamReader reader = null;
    try {
      reader = factory.createXMLStreamReader(new StringReader(text));
      return walk(reader);
    } catch (XMLStreamException | RuntimeException failure) {
      if (failure instanceof LogoRejectedException rejected) {
        throw rejected;
      }
      throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
    } finally {
      if (reader != null) {
        try {
          reader.close();
        } catch (XMLStreamException ignored) {
          // Closing a reader over a string cannot lose data.
        }
      }
    }
  }

  /**
   * Walks through the events of the document.
   *
   * @param reader the reader
   * @return the size of the root element
   * @throws XMLStreamException if the document is not well-formed
   */
  private static Size walk(XMLStreamReader reader) throws XMLStreamException {
    Size size = null;
    Deque<Boolean> inert = new ArrayDeque<>();
    int images = 0;
    StringBuilder style = null;
    while (reader.hasNext()) {
      int event = reader.next();
      boolean skipping = !inert.isEmpty() && inert.peek();
      switch (event) {
        case XMLStreamConstants.DTD,
            XMLStreamConstants.ENTITY_REFERENCE,
            XMLStreamConstants.ENTITY_DECLARATION,
            XMLStreamConstants.NOTATION_DECLARATION,
            XMLStreamConstants.PROCESSING_INSTRUCTION ->
            throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
        case XMLStreamConstants.START_ELEMENT -> {
          String namespace = nullToEmpty(reader.getNamespaceURI());
          String name = reader.getLocalName();
          if (skipping) {
            // Metadata and editor data are not shown, but must not hide drawable or active
            // content that an internal reference could bring back (code review 022).
            inertElement(reader, namespace, name);
            inert.push(true);
            continue;
          }
          if (size == null) {
            if (!SVG.equals(namespace) || !"svg".equals(name)) {
              throw new LogoRejectedException(LogoRejectedException.UNSUPPORTED_TYPE);
            }
            size = size(reader);
          }
          if (EDITOR.contains(namespace) || (SVG.equals(namespace) && "metadata".equals(name))) {
            inert.push(true);
            continue;
          }
          element(namespace, name);
          if ("image".equals(name) && ++images > MAX_IMAGES) {
            throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
          }
          attributes(reader, name);
          inert.push(false);
          if ("style".equals(name)) {
            style = new StringBuilder();
          }
        }
        case XMLStreamConstants.END_ELEMENT -> {
          inert.pop();
          if (style != null && "style".equals(reader.getLocalName()) && !skipping) {
            css(style.toString());
            style = null;
          }
        }
        case XMLStreamConstants.CHARACTERS, XMLStreamConstants.CDATA -> {
          if (style != null && !skipping) {
            style.append(reader.getText());
          }
        }
        default -> {
          // Comments, blanks and the end of the document carry nothing that is shown.
        }
      }
    }
    if (size == null) {
      throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
    }
    return size;
  }

  /**
   * Refuses content inside metadata or editor data that would be shown or run elsewhere: SVG and
   * HTML elements, scripts and event attributes.
   *
   * @param reader the reader at the start of the element
   * @param namespace the namespace
   * @param name the local name
   */
  private static void inertElement(XMLStreamReader reader, String namespace, String name) {
    if (SVG.equals(namespace) || XHTML.equals(namespace) || "script".equalsIgnoreCase(name)) {
      throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
    }
    for (int i = 0; i < reader.getAttributeCount(); i++) {
      if (reader.getAttributeLocalName(i).toLowerCase(Locale.ROOT).startsWith("on")) {
        throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
      }
    }
  }

  /**
   * Refuses an element outside the positive list.
   *
   * @param namespace the namespace
   * @param name the local name
   */
  private static void element(String namespace, String name) {
    if (!SVG.equals(namespace)) {
      throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
    }
    if (TEXT.contains(name)) {
      throw new LogoRejectedException(LogoRejectedException.TEXT_NOT_ALLOWED);
    }
    if (!ELEMENTS.contains(name)) {
      throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
    }
  }

  /**
   * Checks the attributes of an accepted element.
   *
   * @param reader the reader at the start of the element
   * @param element the local name of the element
   */
  private static void attributes(XMLStreamReader reader, String element) {
    for (int i = 0; i < reader.getAttributeCount(); i++) {
      String namespace = nullToEmpty(reader.getAttributeNamespace(i));
      String name = reader.getAttributeLocalName(i);
      String value = reader.getAttributeValue(i);
      boolean plain = namespace.isEmpty();
      if (plain && name.toLowerCase(Locale.ROOT).startsWith("on")) {
        throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
      }
      if ("href".equals(name) && (plain || XLINK.equals(namespace))) {
        reference(element, value);
      } else if (XMLConstants.XML_NS_URI.equals(namespace) && "base".equals(name)) {
        throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
      } else if (plain || SVG.equals(namespace)) {
        css(value);
      }
      // Attributes of other namespaces (editor data) are not shown and not evaluated.
    }
  }

  /**
   * Checks a reference: internal, or an embedded PNG in an image element.
   *
   * @param element the element carrying the reference
   * @param value the reference
   */
  private static void reference(String element, String value) {
    String trimmed = value.strip();
    if ("image".equals(element)) {
      if (!trimmed.startsWith(PNG_DATA)) {
        throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
      }
      byte[] png;
      try {
        png = Base64.getMimeDecoder().decode(trimmed.substring(PNG_DATA.length()));
      } catch (IllegalArgumentException malformed) {
        throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
      }
      if (!PngLogoCheck.isPng(png)) {
        throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
      }
      PngLogoCheck.check(png);
      return;
    }
    if (!trimmed.startsWith("#")) {
      throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
    }
  }

  /**
   * Checks style text or an attribute value: references only internal, no import, no script.
   *
   * @param value the text
   */
  private static void css(String value) {
    String lower = value.toLowerCase(Locale.ROOT);
    // CSS escapes such as \\75rl( would hide url( and @import from the checks (review 022).
    if (lower.indexOf('\\') >= 0
        || lower.contains("@import")
        || lower.contains("expression(")
        || lower.contains("javascript:")
        || lower.contains("-moz-binding")) {
      throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
    }
    Matcher url = URL.matcher(lower);
    while (url.find()) {
      if (!url.group(1).startsWith("#")) {
        throw new LogoRejectedException(LogoRejectedException.FORBIDDEN_CONTENT);
      }
    }
  }

  /**
   * The size of the root element from width and height in pixels, otherwise from the view box
   * (research R4).
   *
   * @param reader the reader at the root element
   * @return the size
   */
  private static Size size(XMLStreamReader reader) {
    Double width = pixels(reader.getAttributeValue(null, "width"));
    Double height = pixels(reader.getAttributeValue(null, "height"));
    if (width == null || height == null) {
      String viewBox = reader.getAttributeValue(null, "viewBox");
      if (viewBox == null) {
        throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
      }
      java.util.List<String> parts = new java.util.ArrayList<>();
      Matcher number = NUMBER.matcher(viewBox);
      while (number.find()) {
        parts.add(number.group());
      }
      if (parts.size() != VIEW_BOX_NUMBERS) {
        throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
      }
      width = Double.parseDouble(parts.get(VIEW_BOX_WIDTH));
      height = Double.parseDouble(parts.get(VIEW_BOX_HEIGHT));
    }
    long w = Math.round(width);
    long h = Math.round(height);
    LogoLimits.requireSides(w, h);
    return new Size((int) w, (int) h);
  }

  /**
   * Reads a length in pixels.
   *
   * @param value the attribute, or {@code null}
   * @return the number, or {@code null} without value or with another unit
   */
  private static @Nullable Double pixels(@Nullable String value) {
    if (value == null) {
      return null;
    }
    Matcher matcher = PIXELS.matcher(value);
    return matcher.matches() ? Double.valueOf(matcher.group(1)) : null;
  }

  /**
   * Lets JSVG load the checked file without external resources and draw it once.
   *
   * @param upload the bytes
   */
  private static void prove(byte[] upload) {
    try {
      SVGDocument document =
          new SVGLoader()
              .load(
                  new ByteArrayInputStream(upload),
                  NO_BASE,
                  LoaderContext.builder()
                      .externalResourcePolicy(ResourcePolicy.DENY_EXTERNAL)
                      .build());
      if (document == null) {
        throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
      }
      BufferedImage proof = new BufferedImage(PROOF_SIDE, PROOF_SIDE, BufferedImage.TYPE_INT_ARGB);
      Graphics2D graphics = proof.createGraphics();
      try {
        document.render(
            (java.awt.Component) null, graphics, new ViewBox(0, 0, PROOF_SIDE, PROOF_SIDE));
      } finally {
        graphics.dispose();
      }
    } catch (RuntimeException failure) {
      if (failure instanceof LogoRejectedException rejected) {
        throw rejected;
      }
      throw new LogoRejectedException(LogoRejectedException.UNREADABLE);
    }
  }

  /**
   * Replaces {@code null} by an empty text.
   *
   * @param value the value
   * @return the value or empty
   */
  private static String nullToEmpty(@Nullable String value) {
    return value == null ? "" : value;
  }

  /**
   * The size of the logo.
   *
   * @param width the width in user units
   * @param height the height in user units
   */
  private record Size(int width, int height) {}
}
