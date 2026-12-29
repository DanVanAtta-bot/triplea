package games.strategy.triplea.ai.pro;

import static games.strategy.triplea.delegate.GameDataTestUtil.addTo;
import static games.strategy.triplea.delegate.GameDataTestUtil.armour;
import static games.strategy.triplea.delegate.GameDataTestUtil.artillery;
import static games.strategy.triplea.delegate.GameDataTestUtil.british;
import static games.strategy.triplea.delegate.GameDataTestUtil.germans;
import static games.strategy.triplea.delegate.GameDataTestUtil.infantry;
import static games.strategy.triplea.delegate.GameDataTestUtil.removeFrom;
import static games.strategy.triplea.delegate.GameDataTestUtil.russians;
import static games.strategy.triplea.delegate.GameDataTestUtil.territory;
import static org.assertj.core.api.Assertions.assertThat;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.triplea.ai.pro.data.ProPurchaseOption;
import games.strategy.triplea.ai.pro.data.ProPurchaseOptionMap;
import games.strategy.triplea.xml.TestMapGameData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/// Germany is next to Poland, and Poland next to the Russian East Poland and Baltic States.
class ProPurchaseQueueTest {
  private final GameData ww2v3 = TestMapGameData.WW2V3_1941.getGameData();
  private final GamePlayer germans = germans(ww2v3);
  private final GamePlayer russians = russians(ww2v3);

  @BeforeEach
  void clearTheBoard() {
    for (final Territory t : ww2v3.getMap().getTerritories()) {
      removeFrom(t, t.getUnits());
    }
  }

  /// Armour bought in Germany attacks East Poland next turn. The units in Poland can join it;
  /// the infantry in Germany and any bought now are a turn late.
  @Test
  void aWaveIsWhatReachesTheEnemyTogetherWithFastUnitsBoughtNow() {
    addTo(territory("Poland", ww2v3), infantry(ww2v3).create(3, germans));
    addTo(territory("Poland", ww2v3), artillery(ww2v3).create(1, germans));
    addTo(territory("Germany", ww2v3), infantry(ww2v3).create(5, germans));
    addTo(territory("Germany", ww2v3), armour(ww2v3).create(2, germans));

    final ProPurchaseQueue queue = queue(germans, "Germany").orElseThrow();

    assertThat(queue.distance()).isEqualTo(2);
    assertThat(queue.fastTurns()).isEqualTo(1);
    assertThat(queue.slow()).hasSize(4);
    assertThat(queue.fast()).hasSize(2);
    assertThat(queue.fastRoom(List.of())).isEqualTo(2);
    assertThat(queue.fastRoom(infantry(ww2v3).create(3, germans))).isEqualTo(2);
    assertThat(queue.fastRoom(armour(ww2v3).create(2, germans))).isZero();
  }

  /// Four slow units in Poland cover the two armour in Germany and two more.
  @Test
  void anUpgradeToAFastUnitNeedsASlowUnitOfTheWaveToCoverIt() {
    addTo(territory("Poland", ww2v3), infantry(ww2v3).create(4, germans));
    addTo(territory("Germany", ww2v3), armour(ww2v3).create(2, germans));
    final ProPurchaseQueue queue = queue(germans, "Germany").orElseThrow();
    final List<Unit> bought = new ArrayList<>(infantry(ww2v3).create(3, germans));

    assertThat(queue.allowsUpgrade(bought, option("infantry"), option("armour"))).isTrue();
    bought.addAll(armour(ww2v3).create(1, germans));
    assertThat(queue.allowsUpgrade(bought, option("infantry"), option("armour"))).isTrue();
    assertThat(queue.allowsUpgrade(bought, option("infantry"), option("fighter"))).isTrue();
    bought.addAll(armour(ww2v3).create(1, germans));
    assertThat(queue.allowsUpgrade(bought, option("infantry"), option("armour"))).isFalse();
    assertThat(queue.allowsUpgrade(bought, option("infantry"), option("fighter"))).isFalse();
  }

  /// Poland's two infantry and the one left of those bought are three for three artillery; a
  /// fourth artillery would have no infantry to support.
  @Test
  void anUpgradeToArtilleryNeedsAnInfantryToSupport() {
    addTo(territory("Poland", ww2v3), infantry(ww2v3).create(2, germans));
    final ProPurchaseQueue queue = queue(germans, "Germany").orElseThrow();
    final List<Unit> bought = new ArrayList<>(infantry(ww2v3).create(2, germans));
    bought.addAll(artillery(ww2v3).create(2, germans));

    assertThat(queue.allowsUpgrade(bought, option("infantry"), option("artillery"))).isTrue();
    bought.removeFirst();
    bought.addAll(artillery(ww2v3).create(1, germans));
    assertThat(queue.allowsUpgrade(bought, option("infantry"), option("artillery"))).isFalse();
  }

  /// From Poland the enemy is one step away, so infantry bought there arrives with the armour.
  @Test
  void slowUnitsBoughtNextToTheEnemyCoverTheFastOnesBoughtWithThem() {
    final ProPurchaseQueue queue = queue(germans, "Poland").orElseThrow();

    assertThat(queue.distance()).isEqualTo(1);
    assertThat(queue.fastRoom(infantry(ww2v3).create(3, germans))).isEqualTo(3);
  }

  /// Germany owns the Caucasus, next to Russia, so it earns more than Russia does.
  @Test
  void aFrontCantBeWonAgainstABiggerStackOfARicherEnemy() {
    territory("Caucasus", ww2v3).setOwner(germans);
    addTo(territory("Caucasus", ww2v3), infantry(ww2v3).create(20, germans));
    addTo(territory("Russia", ww2v3), infantry(ww2v3).create(3, russians));

    assertThat(queue(russians, "Russia").orElseThrow().cantBeWon()).isTrue();
    assertThat(queue(germans, "Caucasus").orElseThrow().cantBeWon()).isFalse();
  }

  /// The Russians in East Poland outnumber the Germans in Poland, but Germany earns more.
  @Test
  void aFrontCanBeWonAgainstABiggerStackOfAPoorerEnemy() {
    territory("Caucasus", ww2v3).setOwner(germans);
    addTo(territory("East Poland", ww2v3), infantry(ww2v3).create(20, russians));
    addTo(territory("Poland", ww2v3), infantry(ww2v3).create(3, germans));

    assertThat(queue(germans, "Germany").orElseThrow().cantBeWon()).isFalse();
  }

  /// No enemy land can be walked to from the United Kingdom.
  @Test
  void aFactoryWithoutALandFrontHasNoQueue() {
    assertThat(queue(british(ww2v3), "United Kingdom")).isEmpty();
  }

  private Optional<ProPurchaseQueue> queue(final GamePlayer player, final String factory) {
    return ProPurchaseQueue.find(
        ww2v3,
        player,
        territory(factory, ww2v3),
        new ProPurchaseOptionMap(player, ww2v3).getLandOptions());
  }

  private ProPurchaseOption option(final String unitType) {
    final ProPurchaseOptionMap options = new ProPurchaseOptionMap(germans, ww2v3);
    final List<ProPurchaseOption> landAndAir = new ArrayList<>(options.getLandOptions());
    landAndAir.addAll(options.getAirOptions());
    return landAndAir.stream()
        .filter(o -> o.getUnitType().getName().equals(unitType))
        .findFirst()
        .orElseThrow();
  }
}
