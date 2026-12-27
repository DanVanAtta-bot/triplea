package org.triplea.java;

import java.awt.Color;
import java.util.Random;
import lombok.experimental.UtilityClass;

@UtilityClass
public class ColorUtils {
  /** WCAG asks for 4.5, but pure red with that is still dim on a near-black theme. */
  private static final double MIN_TEXT_CONTRAST = 6;

  // above this relative luminance black text has the higher WCAG contrast ratio than white
  private static final double BLACK_TEXT_MIN_LUMINANCE = Math.sqrt(1.05 * 0.05) - 0.05;

  /**
   * Returns a color parsed from the provided input hex string.
   *
   * @param colorString EG: 00FF00, FF00FF, 000000
   */
  public Color fromHexString(final String colorString) {
    if (colorString.length() != 6) {
      throw new IllegalArgumentException(
          "Colors must be 6 digit hex numbers, eg FF0011, not: " + colorString);
    }
    try {
      return new Color(Integer.decode("0x" + colorString));
    } catch (final NumberFormatException nfe) {
      throw new IllegalArgumentException(
          "Colors must be 6 digit hex numbers, eg FF0011, not: "
              + colorString
              + ", "
              + nfe.getMessage(),
          nfe);
    }
  }

  /** Returns a randomly generated color using a fixed random seed. */
  public Color randomColor(final long randomSeed) {
    final Random random = new Random(randomSeed);
    return Color.getHSBColor(random.nextFloat(), random.nextFloat(), random.nextFloat());
  }

  /** Black or white, whichever has the higher WCAG contrast ratio on the background. */
  public Color getContrastingTextColor(final Color background) {
    return relativeLuminance(background) > BLACK_TEXT_MIN_LUMINANCE ? Color.BLACK : Color.WHITE;
  }

  /**
   * The text color, made lighter or darker just as far as it takes to read it on the background.
   */
  public Color getReadableTextColor(final Color color, final Color background) {
    final Color extreme = getContrastingTextColor(background);
    Color readable = color;
    for (int percent = 5;
        percent <= 100 && contrastRatio(readable, background) < MIN_TEXT_CONTRAST;
        percent += 5) {
      readable = mix(color, extreme, percent);
    }
    return readable;
  }

  private Color mix(final Color color, final Color other, final int percentOfOther) {
    return new Color(
        mix(color.getRed(), other.getRed(), percentOfOther),
        mix(color.getGreen(), other.getGreen(), percentOfOther),
        mix(color.getBlue(), other.getBlue(), percentOfOther));
  }

  private int mix(final int channel, final int other, final int percentOfOther) {
    return (channel * (100 - percentOfOther) + other * percentOfOther) / 100;
  }

  private double contrastRatio(final Color first, final Color second) {
    final double firstLuminance = relativeLuminance(first);
    final double secondLuminance = relativeLuminance(second);
    return (Math.max(firstLuminance, secondLuminance) + 0.05)
        / (Math.min(firstLuminance, secondLuminance) + 0.05);
  }

  // https://www.w3.org/TR/WCAG21/#dfn-relative-luminance
  private double relativeLuminance(final Color color) {
    return 0.2126 * linear(color.getRed())
        + 0.7152 * linear(color.getGreen())
        + 0.0722 * linear(color.getBlue());
  }

  private double linear(final int channel) {
    final double value = channel / 255.0;
    return value <= 0.040_45 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
  }
}
