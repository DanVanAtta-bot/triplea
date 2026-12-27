package org.triplea.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ColorUtilsTest {

  @Test
  void verifyColorConstruction() {
    assertThat(ColorUtils.fromHexString("000000")).isEqualTo(Color.BLACK);
    assertThat(ColorUtils.fromHexString("FFFFFF")).isEqualTo(Color.WHITE);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "12345", "1234567", "ZZ00ZZ"})
  void illegalArgsWillThrow(final String illegalValue) {
    assertThrows(IllegalArgumentException.class, () -> ColorUtils.fromHexString(illegalValue));
  }

  @ParameterizedTest
  @CsvSource({
    "0000FF, 141318, 8C8CFF",
    "FF0000, 141318, FF5959",
    "00FFFF, F5F6F7, 006666",
    "00FF00, F5F6F7, 006600",
    "808080, 808080, 000000"
  })
  void unreadableColorIsShiftedTowardsBlackOrWhite(
      final String color, final String background, final String expected) {
    assertThat(
            ColorUtils.getReadableTextColor(
                ColorUtils.fromHexString(color), ColorUtils.fromHexString(background)))
        .isEqualTo(ColorUtils.fromHexString(expected));
  }

  @Test
  void readableColorIsKept() {
    assertThat(ColorUtils.getReadableTextColor(Color.CYAN, Color.BLACK)).isEqualTo(Color.CYAN);
  }
}
