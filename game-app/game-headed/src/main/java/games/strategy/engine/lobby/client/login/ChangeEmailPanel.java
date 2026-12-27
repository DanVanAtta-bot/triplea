package games.strategy.engine.lobby.client.login;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.ui.FormPanel;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JPanel;
import javax.swing.JTextField;
import org.triplea.domain.data.PlayerEmailValidation;
import org.triplea.http.client.lobby.LobbyConstants;
import org.triplea.swing.JButtonBuilder;
import org.triplea.swing.JTextFieldBuilder;

/** The form to change the email address of the player's account. */
final class ChangeEmailPanel extends FormPanel {
  private static final long serialVersionUID = 6051829374650192837L;

  private final JTextField emailField =
      JTextFieldBuilder.builder().columns(20).maxLength(LobbyConstants.EMAIL_MAX_LENGTH).build();

  ChangeEmailPanel(final Consumer<ChangeEmailPanel> onChange, final Runnable onCancel) {
    final JPanel fields = newFieldsPanel();
    addField(fields, I18n.text("lobby.ChangeEmailPanel.email"), emailField);
    layoutForm(
        I18n.text("lobby.ChangeEmailPanel.banner"),
        fields,
        emailField,
        List.of(
            new JButtonBuilder(I18n.text("common.ok"))
                .actionListener(
                    () -> {
                      if (PlayerEmailValidation.isValid(emailField.getText())) {
                        onChange.accept(this);
                      } else {
                        showError(I18n.text("lobby.CreateAccountPanel.emailInvalid"));
                      }
                    })
                .build(),
            new JButtonBuilder(I18n.text("common.cancel")).actionListener(onCancel).build()));
  }

  void setEmail(final String email) {
    emailField.setText(email);
  }

  String getEmail() {
    return emailField.getText();
  }
}
