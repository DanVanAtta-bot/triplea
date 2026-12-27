package games.strategy.engine.lobby.client.ui.action;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.ui.Messages;
import java.awt.Frame;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nonnull;
import javax.swing.JComboBox;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import org.triplea.swing.jpanel.JPanelBuilder;

/** A UI-Utility class that can be used to prompt the user for a timespan. */
@Builder
public final class ActionDurationDialog {
  private static final long serialVersionUID = 1367343948352548021L;

  @Builder.Default private int maxDuration = 10_000_000;
  @Builder.Default private List<ActionTimeUnit> timeUnits = List.of(ActionTimeUnit.values());
  @Nonnull private final ActionName actionName;
  @Nonnull private final Frame parent;

  @AllArgsConstructor
  public enum ActionName {
    BAN("lobby.ActionDurationDialog.selectBanDuration"),
    MUTE("lobby.ActionDurationDialog.selectMuteDuration");
    private final String promptKey;
  }

  /** Asks for a timespan, and runs the action with it unless the user cancels. */
  public void prompt(final Consumer<ActionDuration> action) {
    final JComboBox<ActionTimeUnit> timeUnitComboBox =
        new JComboBox<>(timeUnits.toArray(ActionTimeUnit[]::new));
    final JSpinner durationSpinner = new JSpinner(new SpinnerNumberModel(15, 1, maxDuration, 1));

    Messages.confirm(
        parent,
        I18n.text(actionName.promptKey),
        new JPanelBuilder()
            .boxLayoutHorizontal()
            .add(durationSpinner)
            .addHorizontalStrut(5)
            .add(timeUnitComboBox)
            .build(),
        () ->
            action.accept(
                new ActionDuration(
                    (Integer) durationSpinner.getValue(),
                    (ActionTimeUnit) timeUnitComboBox.getSelectedItem())));
  }
}
