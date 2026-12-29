package de.vera.next.annex.internal.document;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.parser.LoaderContext;
import com.github.weisj.jsvg.parser.SVGLoader;
import com.github.weisj.jsvg.parser.resources.ResourcePolicy;
import com.github.weisj.jsvg.view.ViewBox;
import java.awt.Component;
import java.awt.Graphics2D;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;

/**
 * Draws SVGs as vectors into a PDF (043 FR-004, FR-005, research R5, R6). JSVG may not load
 * external resources (plan T-S5).
 */
final class SvgForms {

  /** Where the icons and signs are. */
  private static final String ICONS = "/annex/icons/";

  /** Base address of an SVG without own address; nothing is resolved against it. */
  private static final URI NO_BASE = URI.create("urn:vera:annex");

  /** Utility class. */
  private SvgForms() {}

  /**
   * Draws an icon or sign of the program.
   *
   * @param writer the writer of the document
   * @param name the name of the file without ending
   * @param size width and height in points
   * @return the form
   */
  static PdfTemplate icon(PdfWriter writer, String name, float size) {
    try (InputStream in = SvgForms.class.getResourceAsStream(ICONS + name + ".svg")) {
      if (in == null) {
        throw new IllegalStateException("icon missing: " + name);
      }
      return draw(writer, in.readAllBytes(), size, size);
    } catch (IOException failure) {
      throw new IllegalStateException("icon not readable: " + name, failure);
    }
  }

  /**
   * Draws an SVG.
   *
   * @param writer the writer of the document
   * @param svg the SVG
   * @param width the width in points
   * @param height the height in points
   * @return the form
   * @throws IllegalArgumentException if it is no drawable SVG
   */
  static PdfTemplate draw(PdfWriter writer, byte[] svg, float width, float height) {
    SVGDocument drawing =
        new SVGLoader()
            .load(
                new ByteArrayInputStream(svg),
                NO_BASE,
                LoaderContext.builder()
                    .externalResourcePolicy(ResourcePolicy.DENY_EXTERNAL)
                    .build());
    if (drawing == null) {
      throw new IllegalArgumentException("no drawable SVG");
    }
    PdfTemplate form = writer.getDirectContent().createTemplate(width, height);
    Graphics2D graphics = form.createGraphicsShapes(width, height);
    try {
      drawing.render((Component) null, graphics, new ViewBox(0, 0, width, height));
    } finally {
      graphics.dispose();
    }
    return form;
  }
}
