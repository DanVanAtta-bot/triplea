package games.strategy.engine.framework.network.ui;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.ui.Messages;
import games.strategy.net.INode;
import games.strategy.net.IServerMessenger;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.util.TreeSet;
import javax.swing.AbstractAction;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;

/** An action for booting a player from a network game. */
public class BootPlayerAction extends AbstractAction {
  private static final long serialVersionUID = 2799566047887167058L;
  private final Component parent;
  private final IServerMessenger messenger;

  public BootPlayerAction(final Component parent, final IServerMessenger messenger) {
    super(I18n.text("setup.BootPlayerAction.title"));
    this.parent = parent;
    this.messenger = messenger;
  }

  @Override
  public void actionPerformed(final ActionEvent e) {
    final DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
    final JComboBox<String> combo = new JComboBox<>(model);
    model.addElement("");
    for (final INode node : new TreeSet<>(messenger.getNodes())) {
      if (!node.equals(messenger.getLocalNode())) {
        model.addElement(node.getName());
      }
    }
    if (model.getSize() == 1) {
      Messages.showError(
          parent,
          I18n.text("setup.BootPlayerAction.noRemotePlayers.title"),
          I18n.text("setup.BootPlayerAction.noRemotePlayers"));
      return;
    }
    Messages.confirm(
        parent,
        I18n.text("setup.BootPlayerAction.selectPlayer"),
        combo,
        () -> boot((String) combo.getSelectedItem()));
  }

  private void boot(final String name) {
    for (final INode node : messenger.getNodes()) {
      if (node.getName().equals(name)) {
        messenger.removeConnection(node);
      }
    }
  }
}
