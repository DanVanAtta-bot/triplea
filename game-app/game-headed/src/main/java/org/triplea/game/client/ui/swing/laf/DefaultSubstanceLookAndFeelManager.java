package org.triplea.game.client.ui.swing.laf;

import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.util.Collection;
import java.util.List;
import javax.swing.UIManager;

/** Look-and-feel manager providing FlatLaf themes as available options. */
public final class DefaultSubstanceLookAndFeelManager implements SubstanceLookAndFeelManager {
  @Override
  public String getDefaultLookAndFeelClassName() {
    return TripleaDarkLaf.class.getName();
  }

  @Override
  public Collection<UIManager.LookAndFeelInfo> getInstalledLookAndFeels() {
    return List.of(
        new UIManager.LookAndFeelInfo(TripleaDarkLaf.NAME, TripleaDarkLaf.class.getName()),
        new UIManager.LookAndFeelInfo(TripleaLightLaf.NAME, TripleaLightLaf.class.getName()),
        new UIManager.LookAndFeelInfo("FlatLaf Light", FlatLightLaf.class.getName()),
        new UIManager.LookAndFeelInfo("FlatLaf Dark", FlatDarkLaf.class.getName()),
        new UIManager.LookAndFeelInfo("FlatLaf IntelliJ", FlatIntelliJLaf.class.getName()),
        new UIManager.LookAndFeelInfo("FlatLaf Darcula", FlatDarculaLaf.class.getName()));
  }

  @Override
  public void initialize() {
    // FlatLaf.properties in this package: shapes and the "primary" button style for all themes
    FlatLaf.registerCustomDefaultsSource(DefaultSubstanceLookAndFeelManager.class.getPackageName());
  }

  @Override
  public void removeLaunchScreenStyle() {
    FlatLaf.unregisterCustomDefaultsSource(
        DefaultSubstanceLookAndFeelManager.class.getPackageName());
  }

  @Override
  public String getGameLookAndFeelClassName(final String launchScreensClassName) {
    if (launchScreensClassName.equals(TripleaDarkLaf.class.getName())) {
      return FlatDarkLaf.class.getName();
    }
    if (launchScreensClassName.equals(TripleaLightLaf.class.getName())) {
      return FlatLightLaf.class.getName();
    }
    return launchScreensClassName;
  }
}
