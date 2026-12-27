package games.strategy.engine.auto.update;

import com.formdev.flatlaf.FlatClientProperties;
import games.strategy.engine.auto.update.EngineVersionCheck.Finding;
import games.strategy.engine.framework.I18n;
import games.strategy.triplea.UrlConstants;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.Optional;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import org.triplea.java.ThreadRunner;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.JEditorPaneWithClickableLinks;
import org.triplea.swing.JTextAreaBuilder;

/** Looks for a newer build of TripleA when it is created, and offers it to the player. */
public class UpdatePanel extends JPanel {
  private static final long serialVersionUID = 5130276459836127741L;

  public UpdatePanel() {
    super(new BorderLayout(0, 12));
    final JLabel title = new JLabel(I18n.text("setup.EngineVersionCheck.title"));
    title.putClientProperty(FlatClientProperties.STYLE_CLASS, "h1");
    add(title, BorderLayout.NORTH);
    final JLabel searching = new JLabel(I18n.text("setup.UpdatePanel.searching"));
    searching.setVerticalAlignment(JLabel.TOP);
    add(searching, BorderLayout.CENTER);
    ThreadRunner.runInNewThread(
        () -> {
          final Optional<Finding> finding = EngineVersionCheck.find(this, true);
          SwingUtilities.invokeLater(
              () -> {
                remove(searching);
                show(
                    finding.orElseGet(
                        () ->
                            new Finding(
                                I18n.text(
                                    "setup.EngineVersionCheck.serverUnreachable",
                                    UrlConstants.DOWNLOAD_WEBSITE),
                                null,
                                null)));
              });
        });
  }

  private void show(final Finding finding) {
    final JPanel content = new JPanel(new BorderLayout(0, 12));
    content.add(
        BasicHTML.isHTMLString(finding.message())
            ? new JEditorPaneWithClickableLinks(finding.message())
            : JTextAreaBuilder.builder().text(finding.message()).readOnly().build(),
        BorderLayout.NORTH);
    if (finding.action() != null) {
      final JButton button =
          new JButtonBuilder(finding.actionName())
              .actionListener(() -> ThreadRunner.runInNewThread(finding.action()))
              .build();
      button.putClientProperty(FlatClientProperties.STYLE_CLASS, "primary");
      final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
      buttons.add(button);
      content.add(buttons, BorderLayout.CENTER);
    }
    add(content, BorderLayout.CENTER);
    revalidate();
    repaint();
  }
}
