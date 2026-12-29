package games.strategy.engine.framework.startup.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Suppliers;
import com.google.common.html.HtmlEscapers;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.map.file.system.loader.InstalledMapsListing;
import games.strategy.engine.framework.startup.ui.RecentSaves.RecentSave;
import games.strategy.engine.framework.startup.ui.panels.main.game.selector.MapThumbnail;
import games.strategy.engine.framework.ui.Messages;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.HierarchyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingWorker;
import lombok.extern.slf4j.Slf4j;
import org.triplea.swing.key.binding.KeyCode;
import org.triplea.swing.key.binding.SwingKeyBinding;

/**
 * The welcome screen beside the {@link MainMenu}: offers to continue one of the last games, or the
 * one whose path or file name the player pastes. The map of the newest one fills the screen behind
 * them.
 */
@Slf4j
public class MetaSetupPanel extends MenuPanel {
  private static final long serialVersionUID = 3926503672972937677L;

  /** The size of the map picture beside an older game. */
  private static final Dimension ICON_SIZE = new Dimension(80, 45);

  /** A saved game, with the picture of its map if that is installed and has one. */
  private record Entry(RecentSave save, Optional<BufferedImage> picture) {}

  private final Box saves =
      new Box(BoxLayout.Y_AXIS) {
        private static final long serialVersionUID = 5520931847263519084L;

        @Override
        public Dimension getPreferredSize() {
          // cut off long names in a narrow window instead of scrolling the picture sideways
          return new Dimension(0, super.getPreferredSize().height);
        }
      };
  private final transient Consumer<Path> onContinue;
  @Nullable private transient SwingWorker<Void, Entry> search;
  @Nullable private transient BufferedImage backdrop;

  public MetaSetupPanel(final Consumer<Path> onContinue) {
    this.onContinue = onContinue;
    SwingKeyBinding.addKeyBindingWithMetaAndCtrlMasks(this, KeyCode.V, this::openPastedSave);
    add(saves, BorderLayout.SOUTH);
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

  private void openPastedSave() {
    readClipboard()
        .flatMap(RecentSaves::findByPathOrName)
        .ifPresentOrElse(
            onContinue,
            () ->
                Messages.showWarning(
                    this, null, I18n.text("startup.MetaSetupPanel.nothingToPaste")));
  }

  /** The text, or the path of a file copied in a file manager. */
  private static Optional<String> readClipboard() {
    final Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
    try {
      return clipboard.isDataFlavorAvailable(DataFlavor.javaFileListFlavor)
          ? ((List<?>) clipboard.getData(DataFlavor.javaFileListFlavor))
              .stream().findFirst().map(Object::toString)
          : Optional.of((String) clipboard.getData(DataFlavor.stringFlavor));
    } catch (final UnsupportedFlavorException | IOException | IllegalStateException e) {
      log.info("Could not read the clipboard", e);
      return Optional.empty();
    }
  }

  private SwingWorker<Void, Entry> newSearch() {
    return new SwingWorker<>() {
      @Override
      protected Void doInBackground() {
        final Supplier<InstalledMapsListing> maps =
            Suppliers.memoize(InstalledMapsListing::parseMapFiles);
        new RecentSaves()
            .find(
                save ->
                    publish(
                        new Entry(
                            save,
                            maps.get()
                                .findPreviewImageForMapName(save.content().mapName())
                                .flatMap(MapThumbnail::readImage))),
                this::isCancelled);
        return null;
      }

      @Override
      protected void process(final List<Entry> found) {
        found.forEach(MetaSetupPanel.this::addSave);
        revalidate();
        repaint();
      }
    };
  }

  private void addSave(final Entry entry) {
    if (saves.getComponentCount() == 0) {
      backdrop = entry.picture().orElse(null);
      addNewestSave(entry.save());
    } else {
      addOlderSave(entry);
    }
  }

  private void addNewestSave(final RecentSave save) {
    final JLabel title = new JLabel(save.content().gameName());
    title.putClientProperty("html.disable", true);
    title.putClientProperty(FlatClientProperties.STYLE_CLASS, "h0");
    final JLabel details =
        new JLabel("<html><p style='white-space:nowrap'>" + describeState(save) + "</p></html>");
    final JButton button = new JButton(I18n.text("startup.MetaSetupPanel.continue"));
    button.putClientProperty(FlatClientProperties.STYLE_CLASS, "primary");
    button.addActionListener(e -> onContinue.accept(save.file().path()));
    final Box newest = Box.createVerticalBox();
    newest.setBorder(BorderFactory.createEmptyBorder(0, LaunchScreenStyle.INDENT, 20, 0));
    newest.add(title);
    newest.add(Box.createVerticalStrut(4));
    newest.add(details);
    newest.add(Box.createVerticalStrut(12));
    newest.add(button);
    saves.add(newest);
  }

  private void addOlderSave(final Entry entry) {
    final RecentSave save = entry.save();
    final JButton button =
        new JButton(
            String.format(
                "<html><p style='white-space:nowrap'><span style='font-size:larger'>%s</span><br/>"
                    + "<span style='font-weight:normal'>%s</span></p></html>",
                HtmlEscapers.htmlEscaper().escape(save.content().gameName()), describeState(save)),
            newIcon(entry.picture()));
    button.setIconTextGap(12);
    LaunchScreenStyle.styleAsMenuItem(button, 0);
    button.addActionListener(e -> onContinue.accept(save.file().path()));
    saves.add(button);
  }

  /** Blank without a picture, so that the names stay in line. */
  private static Icon newIcon(final Optional<BufferedImage> picture) {
    final BufferedImage icon =
        new BufferedImage(ICON_SIZE.width, ICON_SIZE.height, BufferedImage.TYPE_INT_ARGB);
    picture.ifPresent(
        image -> {
          final double scale = coverScale(image, ICON_SIZE);
          final Graphics2D g = icon.createGraphics();
          // the smooth scaling of an Image, as bilinear drawing skips pixels at this size
          final Image small =
              new ImageIcon(
                      image.getScaledInstance(
                          (int) Math.ceil(image.getWidth() * scale),
                          (int) Math.ceil(image.getHeight() * scale),
                          Image.SCALE_SMOOTH))
                  .getImage();
          g.drawImage(
              small,
              (ICON_SIZE.width - small.getWidth(null)) / 2,
              (ICON_SIZE.height - small.getHeight(null)) / 2,
              null);
          g.dispose();
        });
    return new ImageIcon(icon);
  }

  /** The round, when it was played and where it is saved, as HTML. */
  private static String describeState(final RecentSave save) {
    final String fileName = save.file().path().getFileName().toString();
    final String lastPlayed =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(save.file().lastModified()));
    return String.format(
        "%s &middot; %s &middot; %s",
        I18n.text("startup.MetaSetupPanel.round", save.content().round()),
        lastPlayed,
        save.file().isAutoSave()
            ? I18n.text("startup.MetaSetupPanel.autosave")
            : HtmlEscapers.htmlEscaper().escape(fileName));
  }

  @Override
  protected void paintComponent(final Graphics g) {
    super.paintComponent(g);
    if (backdrop != null) {
      final Graphics2D g2 = (Graphics2D) g.create();
      paintBackdrop(g2, backdrop, getSize(), saves.getY(), getBackground());
      g2.dispose();
    }
  }

  /**
   * Fills the size with the picture, shaded in the background color: a little everywhere, fully at
   * the left edge towards the menu, and so much from {@code textTop} down that text on any picture
   * is as readable as on the plain background.
   */
  @VisibleForTesting
  static void paintBackdrop(
      final Graphics2D g,
      final BufferedImage picture,
      final Dimension size,
      final int textTop,
      final Color background) {
    final double scale = coverScale(picture, size);
    final int width = (int) Math.ceil(picture.getWidth() * scale);
    final int height = (int) Math.ceil(picture.getHeight() * scale);
    g.setRenderingHint(
        RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    // the text covers the lower part, so the upper part of the map is the one to show
    g.drawImage(picture, (size.width - width) / 2, 0, width, height, null);

    g.setColor(withAlpha(background, 80));
    g.fillRect(0, 0, size.width, size.height);
    final int menuShade = size.width / 3;
    g.setPaint(new GradientPaint(0, 0, background, menuShade, 0, withAlpha(background, 0)));
    g.fillRect(0, 0, menuShade, size.height);
    final int aboveText = Math.min(200, textTop);
    g.setPaint(
        new GradientPaint(
            0,
            textTop - aboveText,
            withAlpha(background, 0),
            0,
            textTop,
            withAlpha(background, 205)));
    g.fillRect(0, textTop - aboveText, size.width, aboveText);
    g.setPaint(
        new GradientPaint(
            0, textTop, withAlpha(background, 205), 0, size.height, withAlpha(background, 245)));
    g.fillRect(0, textTop, size.width, size.height - textTop);
  }

  /** The scale at which the picture leaves no edge of the size empty. */
  private static double coverScale(final BufferedImage picture, final Dimension size) {
    return Math.max(
        (double) size.width / picture.getWidth(), (double) size.height / picture.getHeight());
  }

  private static Color withAlpha(final Color color, final int alpha) {
    return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
  }

  @Override
  public void cancel() {
    if (search != null) {
      search.cancel(false);
    }
  }
}
