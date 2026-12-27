package org.triplea.sound;

import games.strategy.engine.data.properties.PropertiesUi;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.ui.Messages;
import games.strategy.triplea.settings.BooleanClientSettingPersistence;
import games.strategy.triplea.settings.ClientSetting;
import java.util.List;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import org.triplea.swing.JMenuItemBuilder;
import org.triplea.swing.JMenuItemCheckBoxBuilder;
import org.triplea.swing.key.binding.KeyCode;

/** Sound option window framework. */
public final class SoundOptions {
  private SoundOptions() {}

  /** Builds a "Sound Options" menu item. */
  public static JMenuItem buildSoundOptionsMenuItem() {
    final JMenuItemBuilder itemBuilder =
        new JMenuItemBuilder(I18n.text("calc.SoundOptions.title"), KeyCode.S);

    if (ClipPlayer.hasAudio()) {
      itemBuilder.actionListener(SoundOptions::showSoundOptions);
    } else {
      itemBuilder.disabled(I18n.text("calc.SoundOptions.noAudioDevice"));
    }

    return itemBuilder.build();
  }

  private static void showSoundOptions() {
    final List<SoundOptionCheckBox> properties = SoundPath.getSoundOptions();
    Messages.ask(
            null,
            JOptionPane.PLAIN_MESSAGE,
            I18n.text("calc.SoundOptions.title"),
            new PropertiesUi(properties, true),
            I18n.text("common.ok"),
            I18n.text("calc.SoundOptions.selectAll"),
            I18n.text("calc.SoundOptions.selectNone"),
            I18n.text("common.cancel"))
        .thenAccept(option -> SwingUtilities.invokeLater(() -> save(properties, option)));
  }

  private static void save(final List<SoundOptionCheckBox> properties, final int option) {
    if (option < 0 || option > 2) {
      return;
    }
    for (final SoundOptionCheckBox property : properties) {
      if (option > 0) {
        property.setValue(option == 1);
      }
      ClipPlayer.setSoundClipMute(property.getClipName(), !property.getValue());
    }
    ClipPlayer.saveSoundPreferences();
  }

  /** Builds a checkbox menu item to turn sounds on or off. */
  public static JMenuItem buildGlobalSoundSwitchMenuItem() {
    final JMenuItem enableSoundMenuItem =
        new JMenuItemCheckBoxBuilder(I18n.text("calc.SoundOptions.enableSound"), KeyCode.N)
            .bindSetting(new BooleanClientSettingPersistence(ClientSetting.soundEnabled))
            .build();

    if (!ClipPlayer.hasAudio()) {
      enableSoundMenuItem.setEnabled(false);
      enableSoundMenuItem.setToolTipText(I18n.text("calc.SoundOptions.noAudioDevice"));
    }
    return enableSoundMenuItem;
  }
}
