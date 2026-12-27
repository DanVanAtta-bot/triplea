package games.strategy.engine.framework.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

final class MessageAreaTest {
  private MessageArea area;

  @BeforeEach
  void createArea() throws Exception {
    SwingUtilities.invokeAndWait(() -> area = new MessageArea());
  }

  @Test
  void isOnlyVisibleWhileAMessageIsOpen() throws Exception {
    assertThat(area.isVisible()).isFalse();

    final CompletableFuture<Integer> answer = show("Boot Game", "Are you sure?");
    assertThat(area.isVisible()).isTrue();

    answer.complete(0);
    waitForSwing();
    assertThat(area.isVisible()).isFalse();
  }

  @Test
  void theSameMessageReplacesTheOlderOneWhichCountsAsClosed() throws Exception {
    final CompletableFuture<Integer> first = show("Login Failed", "Name is taken");
    final CompletableFuture<Integer> other = show("Login Failed", "Lobby is down");
    final CompletableFuture<Integer> second = show("Login Failed", "Name is taken");

    assertThat(first).isCompletedWithValue(JOptionPane.CLOSED_OPTION);
    assertThat(other).isNotDone();
    assertThat(second).isNotDone();
    waitForSwing();
    assertThat(area.isVisible()).isTrue();
  }

  @Test
  void onlyWhatThePlayerAskedToSeeClosesOnAnotherScreen() throws Exception {
    final CompletableFuture<Integer> question = show("Boot Game", "Are you sure?");
    final CompletableFuture<Integer> help = new CompletableFuture<>();
    SwingUtilities.invokeAndWait(
        () -> area.show(JOptionPane.PLAIN_MESSAGE, "Help", "Text", List.of("Close"), help));

    area.closeTexts();

    assertThat(help).isCompletedWithValue(JOptionPane.CLOSED_OPTION);
    assertThat(question).isNotDone();
  }

  @Test
  void plainTextsAreEscapedAndTheirLinksCanBeClicked() {
    assertThat(MessageArea.toHtml("a <b>\nsee https://example.com/x"))
        .isEqualTo(
            "<html>a &lt;b&gt;<br>see "
                + "<a href=\"https://example.com/x\">https://example.com/x</a></html>");
    assertThat(MessageArea.toHtml("<html><b>a</b></html>")).isEqualTo("<html><b>a</b></html>");
  }

  private CompletableFuture<Integer> show(final String title, final String text) throws Exception {
    final CompletableFuture<Integer> answer = new CompletableFuture<>();
    SwingUtilities.invokeAndWait(
        () ->
            area.show(JOptionPane.QUESTION_MESSAGE, title, text, List.of("OK", "Cancel"), answer));
    return answer;
  }

  private static void waitForSwing() throws Exception {
    SwingUtilities.invokeAndWait(() -> {});
  }
}
