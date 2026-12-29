package games.strategy.engine.framework.startup.ui;

import games.strategy.engine.data.GameData;
import games.strategy.engine.framework.AutoSaveFileUtils;
import games.strategy.engine.framework.GameDataFileUtils;
import games.strategy.engine.framework.GameDataManager;
import games.strategy.triplea.settings.ClientSetting;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Finds the games that the player saved last. */
@Slf4j
@AllArgsConstructor
public class RecentSaves {
  private static final int MAX_FOUND = 4;

  /**
   * Limits the work: a save must be loaded as a whole to see which game it holds, and a game leaves
   * dozens of autosaves. The next search goes on from there, thanks to the cache.
   */
  private static final Duration MAX_TIME = Duration.ofSeconds(5);

  /** What was read before; the welcome screen is shown time and again. */
  private static final Map<SaveFile, Optional<Content>> contentCache = new ConcurrentHashMap<>();

  private final Function<Path, Optional<Content>> reader;

  RecentSaves() {
    this(RecentSaves::read);
  }

  public record Content(String gameName, String mapName, int round) {}

  public record SaveFile(Path path, long lastModified, boolean isAutoSave) {}

  public record RecentSave(SaveFile file, Content content) {}

  /**
   * Passes on the latest saves, newest first, as they are found. A game writes many autosaves; only
   * the newest one counts, and only if the player hasn't saved that game since.
   */
  void find(final Consumer<RecentSave> onFound, final BooleanSupplier isCancelled) {
    final Set<String> gamesFound = new HashSet<>();
    final Instant deadline = Instant.now().plus(MAX_TIME);
    int found = 0;
    for (final SaveFile file : listNewestFirst()) {
      if (isCancelled.getAsBoolean() || found == MAX_FOUND || Instant.now().isAfter(deadline)) {
        return;
      }
      final Optional<Content> content =
          contentCache.computeIfAbsent(file, key -> reader.apply(key.path()));
      if (content.isEmpty()) {
        continue;
      }
      final boolean isNewGame = gamesFound.add(content.get().gameName());
      if (isNewGame || !file.isAutoSave()) {
        onFound.accept(new RecentSave(file, content.get()));
        found++;
      }
    }
  }

  private static List<SaveFile> listNewestFirst() {
    final List<SaveFile> files = new ArrayList<>();
    final Path folder = ClientSetting.saveGamesFolderPath.getValueOrThrow();
    if (Files.isDirectory(folder)) {
      try (Stream<Path> paths = Files.list(folder)) {
        paths.forEach(path -> files.add(newSaveFile(path, false)));
      } catch (final IOException e) {
        log.info("Could not list the saved games in {}", folder, e);
      }
    }
    AutoSaveFileUtils.getAutoSavePaths().forEach(path -> files.add(newSaveFile(path, true)));
    return files.stream()
        .filter(file -> GameDataFileUtils.isCandidateFileName(file.path().getFileName().toString()))
        .filter(file -> Files.isRegularFile(file.path()))
        .sorted(Comparator.comparingLong(SaveFile::lastModified).reversed())
        .toList();
  }

  private static SaveFile newSaveFile(final Path path, final boolean isAutoSave) {
    final File file = path.toFile();
    return new SaveFile(path, file.lastModified(), isAutoSave);
  }

  private static Optional<Content> read(final Path file) {
    try {
      final GameData data = GameDataManager.loadGameOrThrow(file);
      return Optional.of(
          new Content(data.getGameName(), data.getMapName(), data.getSequence().getRound()));
    } catch (final Exception e) {
      log.info("Not offering a saved game that can't be loaded: {}", file, e);
      return Optional.empty();
    }
  }

  /**
   * Finds the saved game that a text names: by its full path, or by its name in the folder of the
   * saved games or of the autosaves, with or without the extension.
   */
  static Optional<Path> findByPathOrName(final String text) {
    // Windows copies a path in quotes
    final String name = text.strip().replaceAll("^\"|\"$", "");
    final Path folder = ClientSetting.saveGamesFolderPath.getValueOrThrow();
    try {
      return Stream.of(name, GameDataFileUtils.addExtension(name))
          .map(file -> file.startsWith("file:") ? Path.of(URI.create(file)) : Path.of(file))
          // resolving a full path gives that path
          .flatMap(
              file -> Stream.of(folder.resolve(file), folder.resolve("autoSave").resolve(file)))
          .filter(file -> GameDataFileUtils.isCandidateFileName(file.toString()))
          .filter(Files::isRegularFile)
          .findFirst();
    } catch (final IllegalArgumentException e) {
      // any other text, which can't be a path
      return Optional.empty();
    }
  }
}
