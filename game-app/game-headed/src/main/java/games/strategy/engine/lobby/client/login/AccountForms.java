package games.strategy.engine.lobby.client.login;

import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.ui.FormPanel;
import games.strategy.engine.framework.ui.Messages;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.SwingWorker;
import lombok.AllArgsConstructor;
import org.triplea.http.client.web.socket.client.connections.PlayerToLobbyConnection;

/** The forms with which a player who is in the lobby changes their account. */
@AllArgsConstructor
public final class AccountForms {
  private final PlayerToLobbyConnection connection;
  private final Consumer<FormPanel> screen;
  private final Runnable onClose;

  public void changePassword() {
    screen.accept(
        new ChangePasswordPanel(
            form -> {
              final String password = form.getPassword();
              request(
                  form,
                  () -> {
                    connection.getHttpLobbyClient().getUserAccountClient().changePassword(password);
                    return password;
                  },
                  changed -> {
                    form.rememberPassword();
                    close(form, I18n.text("lobby.LobbyLogin.passwordUpdated"));
                  });
            },
            onClose));
  }

  public void changeEmail() {
    final ChangeEmailPanel emailForm =
        new ChangeEmailPanel(
            form -> {
              final String email = form.getEmail();
              request(
                  form,
                  () -> {
                    connection.changeEmail(email);
                    return email;
                  },
                  changed ->
                      close(form, I18n.text("lobby.ChangeEmailPanel.emailUpdated", changed)));
            },
            onClose);
    screen.accept(emailForm);
    request(
        emailForm,
        connection::fetchEmail,
        email -> {
          emailForm.setEmail(email);
          emailForm.showInfo("");
        });
  }

  private void close(final FormPanel form, final String result) {
    if (form.getParent() != null) {
      onClose.run();
    }
    Messages.showInfo(null, I18n.text("common.success"), result);
  }

  private static <T> void request(
      final FormPanel form, final Callable<T> request, final Consumer<T> onAnswer) {
    form.showProgress(I18n.text("lobby.LobbyLogin.connectingToLobby"));
    new SwingWorker<T, Void>() {
      @Override
      protected T doInBackground() throws Exception {
        return request.call();
      }

      @Override
      protected void done() {
        final T answer;
        try {
          answer = get();
        } catch (final InterruptedException e) {
          Thread.currentThread().interrupt();
          return;
        } catch (final ExecutionException e) {
          form.showError(LobbyLogin.describe(e.getCause()));
          return;
        }
        onAnswer.accept(answer);
      }
    }.execute();
  }
}
