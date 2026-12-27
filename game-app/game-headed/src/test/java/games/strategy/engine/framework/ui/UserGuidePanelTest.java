package games.strategy.engine.framework.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

final class UserGuidePanelTest {
  @Test
  void onlyTheArticleOfThePageIsShown() {
    final String html =
        """
        <body><nav>Download</nav><div id="page-content">
        <script>
        run()
        </script><h1>FAQ</h1></div><footer id="footer">About</footer></body>
        """;

    assertThat(UserGuidePanel.extractArticle(html).trim()).isEqualTo("<h1>FAQ</h1></div>");
  }

  @Test
  void aPageWithAnotherLayoutIsShownWhole() {
    assertThat(UserGuidePanel.extractArticle("<h1>FAQ</h1>")).isEqualTo("<h1>FAQ</h1>");
  }

  @ParameterizedTest
  @CsvSource({
    "https://triplea-game.org/user-guide/faq, true",
    "https://triplea-game.org/download/, false",
    "https://youtu.be/user-guide/, false",
    "mailto:someone@example.com, false",
  })
  void linksToOtherPagesLeaveTheGuide(final URI target, final boolean inGuide) {
    assertThat(UserGuidePanel.isInGuide(target)).isEqualTo(inGuide);
  }
}
