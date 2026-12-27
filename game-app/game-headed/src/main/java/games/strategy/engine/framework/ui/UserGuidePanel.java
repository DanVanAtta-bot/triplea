package games.strategy.engine.framework.ui;

import com.google.common.annotations.VisibleForTesting;
import games.strategy.engine.framework.I18n;
import games.strategy.triplea.UrlConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;
import lombok.extern.slf4j.Slf4j;
import org.triplea.awt.OpenFileUtility;
import org.triplea.java.ThreadRunner;
import org.triplea.swing.JButtonBuilder;

/** Shows the user guide of the TripleA website. Links to anything else open in the browser. */
@Slf4j
public class UserGuidePanel extends JPanel {
  private static final long serialVersionUID = 7201938475610293847L;
  private static final URI CONTENTS = URI.create(UrlConstants.USER_GUIDE);

  /** The website's menu, footer and scripts are of no use here. */
  private static final Pattern ARTICLE =
      Pattern.compile("<div id=\"page-content\">(.*?)<footer", Pattern.DOTALL);

  private static final Pattern SCRIPT = Pattern.compile("<script.*?</script>", Pattern.DOTALL);

  private final JEditorPane page = new JEditorPane();
  private final JScrollPane scroll = new JScrollPane(page);
  private final JButton back =
      new JButtonBuilder(I18n.text("startup.MainPanel.btn.Back.Lbl"))
          .actionListener(this::goBack)
          .build();

  /** The page on screen, or on its way, comes first. */
  private final Deque<URI> history = new ArrayDeque<>();

  public UserGuidePanel() {
    super(new BorderLayout(0, 12));
    page.setEditorKit(new GameNotesView.ScalingHtmlEditorKit());
    page.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
    page.setEditable(false);
    page.setOpaque(false);
    page.addHyperlinkListener(
        e -> {
          if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED && e.getURL() != null) {
            follow(URI.create(e.getURL().toString()));
          }
        });
    scroll.setBorder(BorderFactory.createEmptyBorder());

    final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 0));
    buttons.add(back);
    buttons.add(
        new JButtonBuilder(I18n.text("startup.UserGuidePanel.openInBrowser"))
            .actionListener(() -> OpenFileUtility.openUrl(this, history.getFirst().toString()))
            .build());
    add(buttons, BorderLayout.NORTH);
    add(scroll, BorderLayout.CENTER);
    follow(CONTENTS);
  }

  private void follow(final URI target) {
    if (!isInGuide(target)) {
      OpenFileUtility.openUrl(this, target.toString());
    } else if (!history.isEmpty()
        && target.getFragment() != null
        && target.getPath().equals(history.getFirst().getPath())) {
      scrollTo(target.getFragment());
    } else {
      history.addFirst(target);
      load();
    }
  }

  private void goBack() {
    history.removeFirst();
    load();
  }

  @VisibleForTesting
  static boolean isInGuide(final URI target) {
    return CONTENTS.getHost().equals(target.getHost())
        && target.getPath().startsWith(CONTENTS.getPath());
  }

  private void load() {
    final URI target = history.getFirst();
    back.setEnabled(history.size() > 1);
    show(target, I18n.text("startup.UserGuidePanel.loading"));
    ThreadRunner.runInNewThread(
        () -> {
          final String html = fetch(target);
          SwingUtilities.invokeLater(
              () -> {
                // the player may have moved on meanwhile
                if (target.equals(history.getFirst())) {
                  show(target, html);
                }
              });
        });
  }

  private static String fetch(final URI target) {
    try (HttpClient client =
        HttpClient.newBuilder()
            .followRedirects(Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(10))
            .build()) {
      final HttpResponse<String> response =
          client.send(
              HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(20)).build(),
              BodyHandlers.ofString());
      if (response.statusCode() == 200) {
        return extractArticle(response.body());
      }
      log.info("Could not read {}: status {}", target, response.statusCode());
    } catch (final IOException e) {
      log.info("Could not read {}", target, e);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    return I18n.text("startup.UserGuidePanel.unreachable");
  }

  @VisibleForTesting
  static String extractArticle(final String html) {
    final var article = ARTICLE.matcher(html);
    return SCRIPT.matcher(article.find() ? article.group(1) : html).replaceAll("");
  }

  private void show(final URI address, final String html) {
    final HTMLEditorKit kit = (HTMLEditorKit) page.getEditorKit();
    final HTMLDocument document = (HTMLDocument) kit.createDefaultDocument();
    // the text is decoded already
    document.putProperty("IgnoreCharsetDirective", Boolean.TRUE);
    final Color link =
        Optional.ofNullable(UIManager.getColor("TripleA.highlight"))
            .orElseGet(() -> UIManager.getColor("Component.linkColor"));
    if (link != null) {
      document
          .getStyleSheet()
          .addRule(String.format("a { color: #%06x }", link.getRGB() & 0xffffff));
    }
    try {
      document.setBase(address.toURL());
      kit.read(new StringReader(html), document, 0);
    } catch (final IOException | BadLocationException e) {
      throw new IllegalStateException("Could not show " + address, e);
    }
    page.setDocument(document);
    page.setCaretPosition(0);
  }

  private void scrollTo(final String id) {
    final Element element = ((HTMLDocument) page.getDocument()).getElement(id);
    if (element == null) {
      return;
    }
    try {
      final Rectangle2D position = page.modelToView2D(element.getStartOffset());
      scroll.getViewport().setViewPosition(new Point(0, (int) position.getY()));
    } catch (final BadLocationException e) {
      throw new IllegalStateException(e);
    }
  }
}
