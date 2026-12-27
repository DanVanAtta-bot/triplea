package games.strategy.engine.framework.ui;

import com.google.common.annotations.VisibleForTesting;
import games.strategy.engine.framework.lookandfeel.LookAndFeel;
import java.awt.Color;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.regex.Pattern;
import javax.swing.JEditorPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.Element;
import javax.swing.text.StyleConstants;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.ImageView;

/** Component for displaying HTML-formatted game notes. */
public class GameNotesView extends JEditorPane {
  /** Matches the CSS properties 'width' and 'height', but not eg: 'max-width'. */
  private static final Pattern WIDTH_OR_HEIGHT_IN_PIXELS =
      Pattern.compile(
          "(?<![-\\w])((?:width|height)\\s*:\\s*[\\d.]+)\\s*px\\b", Pattern.CASE_INSENSITIVE);

  /** An HTML attribute or CSS property that sets a color, eg: 'bgcolor=', 'background-color:'. */
  private static final Pattern OWN_COLOR =
      Pattern.compile("(?:color|background)\\s*[=:]", Pattern.CASE_INSENSITIVE);

  /** A browser's blue, dark enough for the grey tables that many notes use. */
  private static final Color LINK_IN_COLORED_NOTES = new Color(0x0000CC);

  public GameNotesView() {
    setEditable(false);
    setEditorKit(new ScalingHtmlEditorKit());
    setContentType("text/html");
    // Draw CSS lengths such as 'font-size' and 'margin' at 1px = 1 screen pixel; Swing's default is
    // 30% larger. This has no effect on 'width' and 'height', which 'setText' corrects.
    putClientProperty(JEditorPane.W3C_LENGTH_UNITS, Boolean.TRUE);
  }

  @Override
  public void setText(String text) {
    // Notes with colors of their own are written for a browser, so they need its black text on a
    // white page: in the text color of a dark theme, eg a light table would be unreadable.
    final boolean hasOwnColors = OWN_COLOR.matcher(text).find();
    setForeground(hasOwnColors ? Color.BLACK : UIManager.getColor("EditorPane.foreground"));
    setBackground(hasOwnColors ? Color.WHITE : UIManager.getColor("EditorPane.background"));
    final Color link =
        hasOwnColors ? LINK_IN_COLORED_NOTES : UIManager.getColor("Component.linkColor");
    if (link != null) {
      ((HTMLDocument) getDocument())
          .getStyleSheet()
          .addRule(String.format("a { color: %s }", LookAndFeel.convertColorToHex(link)));
    }
    super.setText(removePixelUnitFromWidthAndHeight(text));
    // Scroll to the top of the notes screen when the text is updated.
    SwingUtilities.invokeLater(() -> scrollRectToVisible(new Rectangle()));
  }

  /**
   * Swing ignores {@link JEditorPane#W3C_LENGTH_UNITS} for the CSS width and height of a block and
   * draws '100px' 130 pixels wide. It draws a number without a unit at its exact size.
   */
  @VisibleForTesting
  static String removePixelUnitFromWidthAndHeight(final String html) {
    return WIDTH_OR_HEIGHT_IN_PIXELS.matcher(html).replaceAll("$1");
  }

  /** HTML kit that scales embedded images down to fit the viewport width. */
  static final class ScalingHtmlEditorKit extends HTMLEditorKit {
    @Override
    public ViewFactory getViewFactory() {
      final ViewFactory delegate = super.getViewFactory();
      return elem -> {
        final Object name = elem.getAttributes().getAttribute(StyleConstants.NameAttribute);
        if (name == HTML.Tag.IMG) {
          return new ScaledImageView(elem);
        }
        return delegate.create(elem);
      };
    }
  }

  /**
   * ImageView that clamps its width to the enclosing viewport, scaling height proportionally so
   * embedded PNGs in game notes don't force the dialog to grow past the viewport.
   */
  private static final class ScaledImageView extends ImageView {
    ScaledImageView(Element elem) {
      super(elem);
    }

    @Override
    public float getPreferredSpan(int axis) {
      final float naturalWidth = super.getPreferredSpan(View.X_AXIS);
      final float naturalHeight = super.getPreferredSpan(View.Y_AXIS);
      final int viewport = getViewportWidth();
      if (viewport <= 0 || naturalWidth <= 0 || naturalWidth <= viewport) {
        return super.getPreferredSpan(axis);
      }
      final float scale = viewport / naturalWidth;
      return axis == View.X_AXIS ? viewport : naturalHeight * scale;
    }

    private int getViewportWidth() {
      Container c = getContainer();
      while (c != null && !(c instanceof JViewport)) {
        c = c.getParent();
      }
      return c == null ? 0 : c.getWidth();
    }
  }
}
