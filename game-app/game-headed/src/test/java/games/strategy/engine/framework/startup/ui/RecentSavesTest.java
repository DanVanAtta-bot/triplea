package games.strategy.engine.framework.startup.ui;

import static org.assertj.core.api.Assertions.assertThat;

import games.strategy.engine.framework.startup.ui.RecentSaves.Content;
import games.strategy.triplea.settings.AbstractClientSettingTestCase;
import games.strategy.triplea.settings.ClientSetting;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

final class RecentSavesTest extends AbstractClientSettingTestCase {
  @TempDir private Path folder;

  @BeforeEach
  void useFolder() throws IOException {
    ClientSetting.saveGamesFolderPath.setValue(folder);
    Files.createDirectories(folder.resolve("autoSave"));
  }

  @Test
  void offersNewestFirstAndOnlyTheLastAutosaveOfEachGame() throws IOException {
    save("autoSave/after.tsvg", "Big World", 50);
    save("autoSave/before.tsvg", "Big World", 40);
    save("mine.tsvg", "Big World", 30);
    save("autoSave/odd.tsvg", "Revised", 20);
    save("notes.txt", "Not a save", 60);

    assertThat(findFileNames()).containsExactly("after.tsvg", "mine.tsvg", "odd.tsvg");
  }

  @Test
  void leavesOutAutosavesOlderThanTheSaveOfThatGame() throws IOException {
    save("mine.tsvg", "Big World", 50);
    save("autoSave/after.tsvg", "Big World", 40);

    assertThat(findFileNames()).containsExactly("mine.tsvg");
  }

  @Test
  void leavesOutFilesThatCannotBeRead() throws IOException {
    save("broken.tsvg", "", 50);
    save("mine.tsvg", "Big World", 40);

    assertThat(findFileNames()).containsExactly("mine.tsvg");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "my game.tsvg",
        "my game",
        " my game.tsvg\n",
        "FOLDER/my game.tsvg",
        "FOLDER/my game",
        "\"FOLDER/my game.tsvg\""
      })
  void findsSaveByPathOrName(final String text) throws IOException {
    save("my game.tsvg", "Big World", 50);

    assertThat(RecentSaves.findByPathOrName(text.replace("FOLDER", folder.toString())))
        .contains(folder.resolve("my game.tsvg"));
  }

  @Test
  void findsSaveByUri() throws IOException {
    save("my game.tsvg", "Big World", 50);
    final Path file = folder.resolve("my game.tsvg");

    assertThat(RecentSaves.findByPathOrName(file.toUri().toString())).contains(file);
  }

  @Test
  void findsSaveOutsideTheFolderByItsPath(@TempDir final Path elsewhere) throws IOException {
    final Path file = Files.writeString(elsewhere.resolve("mail.tsvg"), "Big World");

    assertThat(RecentSaves.findByPathOrName(file.toString())).contains(file);
  }

  @Test
  void findsAutosaveByNameUnlessASaveHasThatName() throws IOException {
    save("autoSave/both.tsvg", "Big World", 50);
    save("both.tsvg", "Big World", 40);
    save("autoSave/after.tsvg", "Big World", 30);

    assertThat(RecentSaves.findByPathOrName("after.tsvg"))
        .contains(folder.resolve("autoSave").resolve("after.tsvg"));
    assertThat(RecentSaves.findByPathOrName("both.tsvg")).contains(folder.resolve("both.tsvg"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "/",
        "gone.tsvg",
        "notes.txt",
        "autoSave",
        "a\0b",
        "file:nowhere",
        "two\nlines"
      })
  void findsNothingInOtherTexts(final String text) throws IOException {
    save("notes.txt", "Not a save", 50);

    assertThat(RecentSaves.findByPathOrName(text)).isEmpty();
  }

  private void save(final String name, final String gameName, final int seconds)
      throws IOException {
    final Path file = Files.writeString(folder.resolve(name), gameName);
    Files.setLastModifiedTime(file, FileTime.fromMillis(seconds * 1000L));
  }

  private List<String> findFileNames() {
    final List<String> names = new ArrayList<>();
    new RecentSaves(RecentSavesTest::read)
        .find(save -> names.add(save.file().path().getFileName().toString()), () -> false);
    return names;
  }

  private static Optional<Content> read(final Path file) {
    try {
      return Optional.of(Files.readString(file))
          .filter(name -> !name.isEmpty())
          .map(name -> new Content(name, name, 1));
    } catch (final IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
