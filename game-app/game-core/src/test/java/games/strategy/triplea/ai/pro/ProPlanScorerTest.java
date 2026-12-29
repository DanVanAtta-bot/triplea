package games.strategy.triplea.ai.pro;

import static games.strategy.triplea.delegate.GameDataTestUtil.addTo;
import static games.strategy.triplea.delegate.GameDataTestUtil.armour;
import static games.strategy.triplea.delegate.GameDataTestUtil.germans;
import static games.strategy.triplea.delegate.GameDataTestUtil.infantry;
import static games.strategy.triplea.delegate.GameDataTestUtil.removeFrom;
import static games.strategy.triplea.delegate.GameDataTestUtil.russians;
import static games.strategy.triplea.delegate.GameDataTestUtil.territory;
import static games.strategy.triplea.delegate.MockDelegateBridge.advanceToStep;
import static games.strategy.triplea.delegate.MockDelegateBridge.newDelegateBridge;
import static org.assertj.core.api.Assertions.assertThat;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.engine.delegate.IDelegateBridge;
import games.strategy.triplea.ai.pro.ProCombatPlan.Attack;
import games.strategy.triplea.ai.pro.data.ProTerritoryManager;
import games.strategy.triplea.settings.ClientSetting;
import games.strategy.triplea.xml.TestMapGameData;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sonatype.goodies.prefs.memory.MemoryPreferences;

/** The Russian army in Moscow, next to one German infantry in West Russia. */
class ProPlanScorerTest {
  private final GameData gameData = TestMapGameData.LHTR.getGameData();
  private final Territory russia = territory("Russia", gameData);
  private final Territory westRussia = territory("West Russia", gameData);
  private final Territory caucasus = territory("Caucasus", gameData);
  private final ProAi ai = new ProAi("Russians", "Hard Beta (AI)", true);
  private List<Unit> russianArmy;

  @BeforeEach
  void clearTheEasternFront() {
    ClientSetting.setPreferences(new MemoryPreferences());
    final IDelegateBridge bridge = newDelegateBridge(russians(gameData));
    advanceToStep(bridge, "russianCombatMove");
    for (final Territory t : gameData.getMap().getTerritories()) {
      removeFrom(t, t.getMatches(unit -> !unit.getUnitAttachment().isInfrastructure()));
    }
    russianArmy = infantry(gameData).create(6, russians(gameData));
    addTo(russia, russianArmy);
    westRussia.setOwner(germans(gameData));
    caucasus.setOwner(germans(gameData));
    addTo(westRussia, infantry(gameData).create(1, germans(gameData)));
  }

  @AfterEach
  void releaseTheSharedBattleCalculator() {
    ai.stopGame();
  }

  private double score(final Map<Territory, Attack> attacks) {
    ai.prepareData(gameData);
    final ProData proData = ai.getProData();
    proData.initializeSimulation(ai, gameData, russians(gameData));
    final ProTerritoryManager manager = new ProTerritoryManager(ai.getCalc(), proData);
    manager.populateAttackOptions();
    return new ProPlanScorer(
            ai.getCalc(),
            proData,
            manager.getAttackOptions().getTerritoryMap(),
            new ProPlaneLandings(ai.getCalc(), proData, List.of(westRussia)),
            new ProCombatPlan(Map.of()),
            new ProCombatPlan.Options(Map.of(), Set.of(), Set.of()),
            Set.of(),
            List.of())
        .score(new ProCombatPlan(attacks));
  }

  @Test
  void aSafeCaptureIsBetterThanStayingHome() {
    assertThat(score(Map.of(westRussia, new Attack(russianArmy, 0))))
        .isGreaterThan(score(Map.of()));
  }

  @Test
  void leavingTheCapitalToAnArmyInReachIsWorseThanStayingHome() {
    addTo(caucasus, armour(gameData).create(3, germans(gameData)));

    assertThat(score(Map.of(westRussia, new Attack(russianArmy, 0)))).isLessThan(score(Map.of()));
  }

  @Test
  void anAttackThatWouldProbablyFailIsUnplayable() {
    addTo(westRussia, infantry(gameData).create(9, germans(gameData)));

    assertThat(score(Map.of(westRussia, new Attack(russianArmy, 0))))
        .isEqualTo(ProPlanScorer.UNPLAYABLE);
  }
}
