package de.vera.next.mandate.internal.document;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.parser.LoaderContext;
import com.github.weisj.jsvg.parser.SVGLoader;
import com.github.weisj.jsvg.parser.resources.ResourcePolicy;
import com.github.weisj.jsvg.view.FloatSize;
import com.github.weisj.jsvg.view.ViewBox;
import de.vera.next.organisation.LogoImage;
import de.vera.next.organisation.LogoNotDrawableException;
import java.awt.Graphics2D;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import org.openpdf.text.Image;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;

/**
 * Prepares the logo of the insurance certificate for the head of every page (022 FR-004, FR-010,
 * research R1, R9).
 *
 * <p>The logo is fitted into an area of at most 40 mm width and 25 mm height without distortion. A
 * PNG is embedded as image; an SVG is drawn with JSVG into a form of the PDF, so it stays a vector
 * drawing and is not embedded as file. JSVG may not load external resources ({@code
 * DENY_EXTERNAL}); the SVG was checked against the positive list before it was stored (FR-003).
 */
final class LogoDrawing {

  /** Points per millimetre. */
  private static final float POINTS_PER_MM = 72f / 25.4f;

  /** Widest logo: 40 mm (Jochen 2026-12-22). */
  static final float MAX_WIDTH = 40 * POINTS_PER_MM;

  /** Highest logo: 25 mm (Jochen 2026-12-22). */
  static final float MAX_HEIGHT = 25 * POINTS_PER_MM;

  /** Space between logo and the text of the head: 4 mm. */
  static final float GAP = 4 * POINTS_PER_MM;

  /** Base address of an SVG without own address; nothing is resolved against it. */
  private static final URI NO_BASE = URI.create("urn:vera:logo");

  /**
   * A logo ready to be placed.
   *
   * @param image the image or form of the PDF
   * @param width the width on the page in points
   * @param height the height on the page in points
   */
  record PlacedLogo(Image image, float width, float height) {}

  /** Utility class. */
  private LogoDrawing() {}

  /**
   * Prepares the logo for the document of this writer.
   *
   * @param writer the writer of the document
   * @param logo the checked logo
   * @return the logo with its size on the page
   * @throws LogoNotDrawableException if it cannot be read or drawn
   */
  static PlacedLogo prepare(PdfWriter writer, LogoImage logo) {
    float scale = Math.min(MAX_WIDTH / logo.width(), MAX_HEIGHT / logo.height());
    float width = logo.width() * scale;
    float height = logo.height() * scale;
    try {
      Image image =
          switch (logo.type()) {
            case PNG -> Image.getInstance(logo.content());
            case SVG -> Image.getInstance(svgForm(writer, logo, width, height));
          };
      image.scaleAbsolute(width, height);
      return new PlacedLogo(image, width, height);
    } catch (LogoNotDrawableException notDrawable) {
      throw notDrawable;
    } catch (IOException | RuntimeException failure) {
      throw new LogoNotDrawableException(failure);
    }
  }

  /**
   * Draws an SVG into a form of the PDF.
   *
   * @param writer the writer
   * @param logo the SVG
   * @param width the width of the form
   * @param height the height of the form
   * @return the form
   */
  private static PdfTemplate svgForm(PdfWriter writer, LogoImage logo, float width, float height) {
    SVGDocument svg =
        new SVGLoader()
            .load(
                new ByteArrayInputStream(logo.content()),
                NO_BASE,
                LoaderContext.builder()
                    .externalResourcePolicy(ResourcePolicy.DENY_EXTERNAL)
                    .build());
    if (svg == null) {
      throw new LogoNotDrawableException();
    }
    FloatSize size = svg.size();
    if (size.width <= 0 || size.height <= 0) {
      throw new LogoNotDrawableException();
    }
    PdfTemplate form = writer.getDirectContent().createTemplate(width, height);
    Graphics2D graphics = form.createGraphicsShapes(width, height);
    try {
      svg.render((java.awt.Component) null, graphics, new ViewBox(0, 0, width, height));
    } finally {
      graphics.dispose();
    }
    return form;
  }
}
