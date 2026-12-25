package games.strategy.engine.framework;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.serializer.JavaParts;
import games.strategy.triplea.xml.TestMapGameData;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TextGameDataReaderTest {

  private final GameData gameData = TestMapGameData.REVISED.getGameData();

  @Test
  void javaEncodedGameDataIsRefusedWhenTheReaderRefusesJavaParts() throws Exception {
    final byte[] save = writeText(gameData);

    assertThatThrownBy(
            () -> TextGameDataReader.load(new ByteArrayInputStream(save), JavaParts.REFUSED))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Save has Java-encoded parts, which are refused here");
  }

  @Test
  void binarySaveIsNotReadAsText() throws Exception {
    final ByteArrayOutputStream save = new ByteArrayOutputStream();
    GameDataManager.saveGameUncompressed(save, gameData, GameDataManager.Options.forSaveGame());

    assertThatThrownBy(
            () ->
                TextGameDataReader.load(
                    new ByteArrayInputStream(save.toByteArray()), JavaParts.REFUSED))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("Not a text-format save");
  }

  @Test
  void newerMajorVersionIsRefused() throws Exception {
    final byte[] save = withFirstLine("TRIPLEA-JSONL v2", writeText(gameData));

    assertThatThrownBy(
            () -> TextGameDataReader.load(new ByteArrayInputStream(save), JavaParts.ACCEPTED))
        .hasMessage(
            "This save game was made with a newer version of TripleA. "
                + "Update TripleA to the latest version to open it.");
  }

  @Test
  void newerMinorVersionIsRead() throws Exception {
    final byte[] save = withFirstLine("TRIPLEA-JSONL v1.1", writeText(gameData));

    final GameData loaded =
        TextGameDataReader.load(new ByteArrayInputStream(save), JavaParts.ACCEPTED);

    assertThat(loaded.getGameName()).isEqualTo(gameData.getGameName());
  }

  private static byte[] withFirstLine(final String firstLine, final byte[] save) {
    final String text = new String(save, StandardCharsets.UTF_8);
    return (firstLine + text.substring(text.indexOf('\n'))).getBytes(StandardCharsets.UTF_8);
  }

  private static byte[] writeText(final GameData data) throws IOException {
    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    TextGameDataWriter.save(out, data);
    return out.toByteArray();
  }
}
