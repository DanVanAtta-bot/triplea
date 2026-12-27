package games.strategy.engine.framework.startup.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

final class MetaSetupPanelTest {
  private static final Dimension SIZE = new Dimension(600, 700);
  private static final int TEXT_TOP = 400;

  /** The colors of the TripleA themes, on the picture that is hardest to read them on. */
  @ParameterizedTest
  @CsvSource({
    "#141318, #e6e1e6, #ffffff",
    "#141318, #a0c4e8, #ffffff",
    "#f5f6f7, #000000, #000000",
    "#f5f6f7, #3b2e8c, #000000"
  })
  void textIsReadableOnAnyPicture(
      final String background, final String text, final String pictureColor) {
    final BufferedImage picture = new BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB);
    final Graphics2D pictureGraphics = picture.createGraphics();
    pictureGraphics.setColor(Color.decode(pictureColor));
    pictureGraphics.fillRect(0, 0, 30, 20);
    pictureGraphics.dispose();
    final BufferedImage screen =
        new BufferedImage(SIZE.width, SIZE.height, BufferedImage.TYPE_INT_RGB);
    final Graphics2D graphics = screen.createGraphics();

    MetaSetupPanel.paintBackdrop(graphics, picture, SIZE, TEXT_TOP, Color.decode(background));

    graphics.dispose();
    for (int y = TEXT_TOP; y < SIZE.height; y++) {
      final Color behindText = new Color(screen.getRGB(SIZE.width - 1, y));
      assertThat(contrast(Color.decode(text), behindText)).as("row %s", y).isGreaterThan(4.5);
    }
  }

  /** The contrast ratio of WCAG 2.1. */
  private static double contrast(final Color a, final Color b) {
    final double luminanceA = luminance(a) + 0.05;
    final double luminanceB = luminance(b) + 0.05;
    return Math.max(luminanceA, luminanceB) / Math.min(luminanceA, luminanceB);
  }

  private static double luminance(final Color color) {
    return 0.2126 * linear(color.getRed())
        + 0.7152 * linear(color.getGreen())
        + 0.0722 * linear(color.getBlue());
  }

  private static double linear(final int channel) {
    final double value = channel / 255.0;
    return value <= 0.040_45 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
  }
}
