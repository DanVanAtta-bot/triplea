package games.strategy.ui;

import static com.google.common.base.Preconditions.checkNotNull;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.MediaTracker;
import java.awt.Polygon;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.image.BufferedImage;
import lombok.experimental.UtilityClass;

/** A collection of methods useful for rendering the UI. */
@UtilityClass
public final class Util {

  private static final Component component =
      new Component() {
        private static final long serialVersionUID = 1800075529163275600L;
      };

  public static void ensureImageLoaded(final Image anImage) {
    final MediaTracker tracker = new MediaTracker(component);
    tracker.addImage(anImage, 1);
    try {
      tracker.waitForAll();
      tracker.removeImage(anImage);
    } catch (final InterruptedException ignored) {
      Thread.currentThread().interrupt();
    }
  }

  public static Image copyImage(final BufferedImage img) {
    final BufferedImage copy = newImage(img.getWidth(), img.getHeight(), false);
    final Graphics2D g = (Graphics2D) copy.getGraphics();
    g.drawImage(img, 0, 0, null);
    g.dispose();
    return copy;
  }

  /**
   * Previously used to use TYPE_INT_BGR and TYPE_INT_ABGR but caused memory problems. Fix is to use
   * 3Byte rather than INT.
   */
  public static BufferedImage newImage(final int width, final int height, final boolean needAlpha) {
    return new BufferedImage(
        width, height, needAlpha ? BufferedImage.TYPE_4BYTE_ABGR : BufferedImage.TYPE_3BYTE_BGR);
  }

  /**
   * Returns the size of the screen associated with the passed window. Note: The returned size is in
   * logical pixels, rather than screen pixels - which is the same unit Swing UI sizes are in.
   */
  public static Dimension getScreenSize(final Window window) {
    final var graphicsConfiguration = window.getGraphicsConfiguration();
    if (graphicsConfiguration == null) {
      return Toolkit.getDefaultToolkit().getScreenSize();
    }
    // Note: The bounds of the graphic config is in logical pixels, which
    // is what we want, unlike gc.getDevice().getDisplayMode().getWidth().
    return graphicsConfiguration.getBounds().getSize();
  }

  /**
   * Returns a new polygon that is a copy of {@code polygon} translated by {@code deltaX} along the
   * x-axis and by {@code deltaY} along the y-axis.
   */
  public static Polygon translatePolygon(
      final Polygon polygon, final int deltaX, final int deltaY) {
    checkNotNull(polygon);

    final Polygon translatedPolygon =
        new Polygon(polygon.xpoints, polygon.ypoints, polygon.npoints);
    translatedPolygon.translate(deltaX, deltaY);
    return translatedPolygon;
  }
}
