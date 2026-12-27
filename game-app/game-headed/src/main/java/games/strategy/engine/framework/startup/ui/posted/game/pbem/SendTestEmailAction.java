package games.strategy.engine.framework.startup.ui.posted.game.pbem;

import com.google.common.annotations.VisibleForTesting;
import games.strategy.engine.ClientFileSystemHelper;
import games.strategy.engine.framework.I18n;
import games.strategy.engine.framework.startup.ui.posted.game.HelpTexts;
import games.strategy.engine.framework.ui.Messages;
import games.strategy.engine.posted.game.pbem.IEmailSender;
import games.strategy.triplea.settings.ClientSetting;
import jakarta.mail.AuthenticationFailedException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import javax.swing.JOptionPane;
import lombok.extern.slf4j.Slf4j;
import org.triplea.java.StringUtils;
import org.triplea.java.ThreadRunner;

@Slf4j
public class SendTestEmailAction {

  /** Tests the email sender, and tells the player the result. */
  void send(final String to) {
    final CompletableFuture<Integer> progress =
        Messages.show(
            null,
            JOptionPane.PLAIN_MESSAGE,
            I18n.text("setup.SendTestEmailAction.title"),
            I18n.text("setup.SendTestEmailAction.sending"));
    ThreadRunner.runInNewThread(
        () -> {
          // initialize to error state, override if successful
          String error = I18n.text("setup.SendTestEmailAction.unknownError");
          try {
            final Path dummy =
                ClientFileSystemHelper.getUserRootFolder().resolve("test-attachment.txt");
            dummy.toFile().deleteOnExit();
            Files.writeString(dummy, "This file would normally be a save game");
            final String html =
                "<html><body><h1>Success</h1><p>This was a test email "
                    + "sent by TripleA<p></body></html>";

            IEmailSender.newInstance("", to).sendEmail("TripleA Test", html, dummy, "dummy.txt");
            // email was sent, or an exception would have been thrown
            error = null;
          } catch (final IOException ioe) {
            error = failureMessage(ioe, ClientSetting.emailServerHost.getValue().orElse(""));
            // Wrong credentials are the user's to fix; a warning or error would open the bug report
            // dialog.
            log.info("Unable to send email, check SMTP server credentials", ioe);
          } finally {
            progress.complete(JOptionPane.CLOSED_OPTION);
            if (error == null) {
              Messages.showInfo(
                  null,
                  I18n.text("setup.SendTestEmailAction.title"),
                  I18n.text("setup.SendTestEmailAction.sent"));
            } else {
              Messages.showError(null, I18n.text("setup.SendTestEmailAction.title"), error);
            }
          }
        });
  }

  @VisibleForTesting
  static String failureMessage(final IOException exception, final String smtpServer) {
    final String error = StringUtils.truncate(exception.getMessage(), 200);
    final boolean gmailRejectedLogin =
        exception.getCause() instanceof AuthenticationFailedException
            && smtpServer.equals(EmailProviderPreset.GMAIL.getServer());
    return gmailRejectedLogin
        ? I18n.text(
            "setup.SendTestEmailAction.failed.gmail", error, HelpTexts.GOOGLE_APP_PASSWORD_HELP_URL)
        : I18n.text("setup.SendTestEmailAction.failed", error);
  }
}
