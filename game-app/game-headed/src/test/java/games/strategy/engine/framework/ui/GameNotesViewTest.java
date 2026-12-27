package games.strategy.engine.framework.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.util.Optional;
import javax.swing.UIManager;
import javax.swing.text.View;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class GameNotesViewTest {
  @Test
  void widthAndHeightInPixelsAreDrawnAtTheirExactSize() {
    final GameNotesView notes = new GameNotesView();

    notes.setText("<html><body><div style=\"width: 100px; height: 200px\">a</div></body></html>");

    final View div = findView(notes.getUI().getRootView(notes), "div").orElseThrow();
    assertThat(div.getPreferredSpan(View.X_AXIS)).isEqualTo(100);
    assertThat(div.getPreferredSpan(View.Y_AXIS)).isEqualTo(200);
  }

  private static Optional<View> findView(final View view, final String elementName) {
    if (elementName.equals(view.getElement().getName())) {
      return Optional.of(view);
    }
    for (int i = 0; i < view.getViewCount(); i++) {
      final Optional<View> found = findView(view.getView(i), elementName);
      if (found.isPresent()) {
        return found;
      }
    }
    return Optional.empty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "<table bgcolor=\"DADADA\"><tr><td>a</td></tr></table>",
        "<div style=\"background-color: white\">a</div>",
        "<font color=660000>a</font>"
      })
  void notesWithColorsOfTheirOwnGetTheWhitePageTheyWereWrittenFor(final String html) {
    final GameNotesView notes = new GameNotesView();

    notes.setText(html);

    assertThat(notes.getBackground()).isEqualTo(Color.WHITE);
    assertThat(notes.getForeground()).isEqualTo(Color.BLACK);
  }

  @Test
  void plainNotesFollowTheTheme() {
    final GameNotesView notes = new GameNotesView();
    notes.setText("<font color=red>notes of the game chosen before</font>");

    notes.setText("<h1>Colorful war</h1>");

    assertThat(notes.getBackground()).isEqualTo(UIManager.getColor("EditorPane.background"));
    assertThat(notes.getForeground()).isEqualTo(UIManager.getColor("EditorPane.foreground"));
  }

  @ParameterizedTest
  @CsvSource({
    "width:100px, width:100",
    "height: 20.5px, height: 20.5",
    "WIDTH : 100 PX, WIDTH : 100",
    "color:red;width:100px;height:50px, color:red;width:100;height:50"
  })
  void pixelUnitIsRemovedFromWidthAndHeight(final String css, final String expected) {
    assertThat(GameNotesView.removePixelUnitFromWidthAndHeight(css)).isEqualTo(expected);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "max-width:100px",
        "border-width:1px",
        "line-height:20px",
        "font-size:12px",
        "width:50%",
        "width:10em"
      })
  void otherPropertiesAndUnitsAreKept(final String css) {
    assertThat(GameNotesView.removePixelUnitFromWidthAndHeight(css)).isEqualTo(css);
  }
}
