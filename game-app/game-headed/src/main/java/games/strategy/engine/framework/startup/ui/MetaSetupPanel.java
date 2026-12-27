package games.strategy.engine.framework.startup.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.google.common.html.HtmlEscapers;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.ui.RecentSaves.RecentSave;
import java.awt.BorderLayout;
import java.awt.event.HierarchyEvent;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingWorker;

/** The welcome screen beside the {@link MainMenu}: offers to continue one of the last games. */
public class MetaSetupPanel extends MenuPanel {
  private static final long serialVersionUID = 3926503672972937677L;

  private final Box saves = Box.createVerticalBox();
  private final transient Consumer<RecentSave> onContinue;
  @Nullable private transient SwingWorker<Void, RecentSave> search;

  public MetaSetupPanel(final Consumer<RecentSave> onContinue) {
    this.onContinue = onContinue;
    add(saves, BorderLayout.NORTH);
    // a hosted or joined game never gets to see this screen, and needs no list of saves
    addHierarchyListener(
        e -> {
          if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0
              && isShowing()
              && search == null) {
            search = newSearch();
            search.execute();
          }
        });
  }

  private SwingWorker<Void, RecentSave> newSearch() {
    return new SwingWorker<>() {
      @Override
      protected Void doInBackground() {
        new RecentSaves().find(this::publish, this::isCancelled);
        return null;
      }

      @Override
      protected void process(final List<RecentSave> found) {
        found.forEach(MetaSetupPanel.this::addSave);
        revalidate();
      }
    };
  }

  private void addSave(final RecentSave save) {
    if (saves.getComponentCount() == 0) {
      final JLabel title = new JLabel(I18n.text("startup.MetaSetupPanel.continue"));
      title.putClientProperty(FlatClientProperties.STYLE_CLASS, "h1");
      title.setBorder(BorderFactory.createEmptyBorder(0, LaunchScreenStyle.INDENT, 12, 0));
      saves.add(title);
    }
    final JButton button = new JButton(describe(save));
    LaunchScreenStyle.styleAsMenuItem(button, 0);
    button.addActionListener(e -> onContinue.accept(save));
    saves.add(button);
  }

  private static String describe(final RecentSave save) {
    final String fileName = save.file().path().getFileName().toString();
    final String lastPlayed =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(save.file().lastModified()));
    return String.format(
        "<html><span style='font-size:larger'>%s</span><br/>"
            + "<span style='font-weight:normal'>%s &middot; %s &middot; %s</span></html>",
        HtmlEscapers.htmlEscaper().escape(save.content().gameName()),
        I18n.text("startup.MetaSetupPanel.round", save.content().round()),
        lastPlayed,
        save.file().isAutoSave()
            ? I18n.text("startup.MetaSetupPanel.autosave")
            : HtmlEscapers.htmlEscaper().escape(fileName));
  }

  @Override
  public void cancel() {
    if (search != null) {
      search.cancel(false);
    }
  }
}
