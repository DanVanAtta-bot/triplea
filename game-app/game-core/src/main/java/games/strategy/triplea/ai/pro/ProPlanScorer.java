package games.strategy.triplea.ai.pro;

import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.triplea.ai.pro.data.ProBattleResult;
import games.strategy.triplea.ai.pro.data.ProOtherMoveOptions;
import games.strategy.triplea.ai.pro.data.ProTerritory;
import games.strategy.triplea.ai.pro.data.ProTerritoryManager;
import games.strategy.triplea.ai.pro.util.ProBattleUtils;
import games.strategy.triplea.ai.pro.util.ProOddsCalculator;
import games.strategy.triplea.ai.pro.util.ProUtils;
import games.strategy.triplea.attachments.TerritoryAttachment;
import games.strategy.triplea.delegate.Matches;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.triplea.java.collections.CollectionUtils;

/**
 * Scores the land attacks of a whole turn in TUV: what our battles and captures gain, minus what
 * planes risk where they land, minus a share of what the enemies then gain in reply.
 */
class ProPlanScorer {
  /** A plan that must not be played, eg: a changed attack that would probably fail. */
  static final double UNPLAYABLE = Double.NEGATIVE_INFINITY;

  /** Strength difference, see {@link ProBattleUtils}, that is enough to attack with. */
  private static final double ENOUGH_STRENGTH = 60;

  /** Strength difference below which the battle calculator counts an attack as hopeless. */
  private static final double HOPELESS_STRENGTH = 45;

  /** Win chance, in percent, from which a strafe would rather take the territory. */
  private static final double MAX_STRAFE_WIN = 50;

  private final ProOddsCalculator calc;
  private final ProData proData;
  private final GamePlayer player;
  private final Map<Territory, ProTerritory> attackMap;
  private final ProPlaneLandings planeLandings;
  private final ProCombatPlan start;
  private final ProCombatPlan.Options options;
  private final Set<Unit> usedElsewhere;

  /** Who defends our land if nobody leaves, with what the capital can still place. */
  private final Map<Territory, List<Unit>> defendersAtHome;

  /** Per set of captured territories, each enemy's reach in turn order. */
  private final Map<Set<Territory>, List<Map<Territory, List<Unit>>>> enemyReach = new HashMap<>();

  /**
   * Creates a scorer for plans that change {@code start}.
   *
   * @param usedElsewhere units that move this turn whatever the plan is
   */
  ProPlanScorer(
      final ProOddsCalculator calc,
      final ProData proData,
      final Map<Territory, ProTerritory> attackMap,
      final ProPlaneLandings planeLandings,
      final ProCombatPlan start,
      final ProCombatPlan.Options options,
      final Set<Unit> usedElsewhere,
      final Collection<Unit> placedInCapital) {
    this.calc = calc;
    this.proData = proData;
    this.player = proData.getPlayer();
    this.attackMap = attackMap;
    this.planeLandings = planeLandings;
    this.start = start;
    this.options = options;
    this.usedElsewhere = usedElsewhere;
    defendersAtHome = findDefendersAtHome(placedInCapital);
  }

  private Map<Territory, List<Unit>> findDefendersAtHome(final Collection<Unit> placedInCapital) {
    final Map<Territory, List<Unit>> defenders = new HashMap<>();
    for (final Territory t : proData.getMyUnitTerritories()) {
      if (Matches.territoryIsLand().and(Matches.isTerritoryAllied(player)).test(t)) {
        defenders.put(t, t.getMatches(Matches.isUnitAllied(player)));
      }
    }
    final Territory capital = proData.getMyCapital();
    if (capital != null && capital.isOwnedBy(player)) {
      defenders
          .computeIfAbsent(capital, t -> t.getMatches(Matches.isUnitAllied(player)))
          .addAll(placedInCapital);
    }
    return defenders;
  }

  double score(final ProCombatPlan plan) {
    final Map<Territory, ProBattleResult> results = new HashMap<>();
    for (final Map.Entry<Territory, ProCombatPlan.Attack> entry : plan.attacks().entrySet()) {
      final Territory t = entry.getKey();
      final ProCombatPlan.Attack attack = entry.getValue();
      final ProBattleResult result = fight(t, attack);
      final boolean isChanged = !attack.equals(start.attacks().get(t));
      if (isChanged && !isPlayable(attack, result)) {
        return UNPLAYABLE;
      }
      results.put(t, result);
    }

    final Set<Unit> moved = new HashSet<>(plan.findAttackers());
    moved.addAll(usedElsewhere);
    double gain = 0;
    for (final Map.Entry<Territory, ProBattleResult> entry : results.entrySet()) {
      final Territory t = entry.getKey();
      final ProBattleResult result = entry.getValue();
      gain +=
          result.getTuvSwing()
              + captureChance(plan.attacks().get(t), result) * worth(t)
              - planeLandings.findLoss(result.getAverageAttackersRemaining(), t, moved);
    }
    return gain - ProCombatMoveAi.TRADE_COUNTER_WEIGHT * findEnemyGain(plan, results, moved);
  }

  /** The cheapest units, in the order a player would commit them, that are enough to attack. */
  List<Unit> chooseAttackers(final Territory target, final List<Unit> candidates) {
    final List<Unit> defenders = attackMap.get(target).getMaxEnemyDefenders(player);
    return findEnough(target, inOrderOfCost(candidates), defenders, ENOUGH_STRENGTH);
  }

  private ProBattleResult fight(final Territory t, final ProCombatPlan.Attack attack) {
    final ProTerritory patd = attackMap.get(t);
    final List<Unit> defenders = patd.getMaxEnemyDefenders(player);
    return attack.isStrafe()
        ? calc.callBattleCalcRetreatAfterRound(
            proData, t, attack.units(), defenders, List.of(), attack.strafeRounds())
        : calc.estimateAttackBattleResults(
            proData, t, attack.units(), defenders, patd.getBombardTerritoryMap().keySet());
  }

  private boolean isPlayable(final ProCombatPlan.Attack attack, final ProBattleResult result) {
    return attack.isStrafe()
        ? attack.units().stream().anyMatch(Matches.unitIsLand())
            && result.getWinPercentage() < MAX_STRAFE_WIN
        : result.getWinPercentage() >= proData.getMinWinPercentage()
            && result.isHasLandUnitRemaining();
  }

  private static double captureChance(
      final ProCombatPlan.Attack attack, final ProBattleResult result) {
    return (attack.isStrafe() ? result.getWinPercentage() : result.getCapturePercentage()) / 100;
  }

  private double worth(final Territory t) {
    return ProCombatMoveAi.tradedTerritoryWorth(t, proData.getData());
  }

  /**
   * What the enemies gain after noncombat move, in which idle units either stay or follow into what
   * was captured, whichever leaves the enemies less.
   */
  private double findEnemyGain(
      final ProCombatPlan plan,
      final Map<Territory, ProBattleResult> results,
      final Set<Unit> moved) {
    final Set<Territory> captured = new HashSet<>();
    final Set<Unit> killed = new HashSet<>();
    results.forEach(
        (t, result) -> {
          if (!plan.attacks().get(t).isStrafe()) {
            captured.add(t);
          }
          killed.addAll(attackMap.get(t).getMaxEnemyDefenders(player));
          killed.removeAll(result.getAverageDefendersRemaining());
        });
    final List<Map<Territory, List<Unit>>> reach =
        enemyReach.computeIfAbsent(captured, this::findEnemyReach).stream()
            .map(enemy -> without(enemy, killed))
            .toList();
    final Map<Territory, List<Unit>> staying = findDefenders(results, captured, moved);
    final double gainIfStaying = findEnemyGain(reach, staying, captured);
    final Map<Territory, List<Unit>> following = sendIdleUnits(staying, captured, moved);
    return following.equals(staying)
        ? gainIfStaying
        : Math.min(gainIfStaying, findEnemyGain(reach, following, captured));
  }

  private double findEnemyGain(
      final List<Map<Territory, List<Unit>>> reach,
      final Map<Territory, List<Unit>> defenders,
      final Set<Territory> captured) {
    return ProEnemyReply.findGain(
        reach,
        defenders,
        (target, available, there) ->
            estimateEnemyAttack(target, available, there, captured.contains(target)));
  }

  private ProEnemyReply.Attack estimateEnemyAttack(
      final Territory target,
      final List<Unit> available,
      final List<Unit> defenders,
      final boolean isRetaken) {
    final List<Unit> enough = findEnough(target, available, defenders, ENOUGH_STRENGTH);
    final List<Unit> attackers =
        enough.isEmpty() ? findEnough(target, available, defenders, HOPELESS_STRENGTH) : enough;
    if (attackers.isEmpty()) {
      return new ProEnemyReply.Attack(0, false, List.of(), defenders);
    }
    final ProBattleResult result =
        calc.calculateBattleResults(proData, target, attackers, defenders, List.of());
    // Land that we took keeps the income of one turn even if it is retaken
    final double worth =
        worth(target) - (isRetaken ? TerritoryAttachment.getProduction(target) : 0);
    final double capture = result.getCapturePercentage() / 100;
    return new ProEnemyReply.Attack(
        result.getTuvSwing() + capture * worth,
        capture > 0.5,
        attackers,
        List.copyOf(result.getAverageDefendersRemaining()));
  }

  /** The shortest start of {@code units} with that much strength, or none if all are too weak. */
  private static List<Unit> findEnough(
      final Territory t,
      final List<Unit> units,
      final Collection<Unit> defenders,
      final double strength) {
    if (units.isEmpty()
        || ProBattleUtils.estimateStrengthDifference(t, units, defenders) < strength) {
      return List.of();
    }
    int tooFew = 0;
    int enough = units.size();
    while (enough - tooFew > 1) {
      final int middle = (tooFew + enough) / 2;
      if (ProBattleUtils.estimateStrengthDifference(t, units.subList(0, middle), defenders)
          < strength) {
        tooFew = middle;
      } else {
        enough = middle;
      }
    }
    return List.copyOf(units.subList(0, enough));
  }

  /** Who stands where after our battles, without planes that fought: those are priced apart. */
  private Map<Territory, List<Unit>> findDefenders(
      final Map<Territory, ProBattleResult> results,
      final Set<Territory> captured,
      final Set<Unit> moved) {
    final Map<Territory, List<Unit>> defenders = new HashMap<>();
    defendersAtHome.forEach(
        (t, units) ->
            defenders.put(t, CollectionUtils.getMatches(units, unit -> !moved.contains(unit))));
    results.forEach(
        (t, result) -> {
          final List<Unit> survivors =
              CollectionUtils.getMatches(
                  result.getAverageAttackersRemaining(), Matches.unitIsNotAir());
          if (captured.contains(t)) {
            defenders.put(t, survivors);
          } else {
            // shortcut: strafers return where they came from; the engine sends them all to one
            // place
            survivors.forEach(
                unit -> {
                  final List<Unit> home = defenders.get(proData.getUnitTerritory(unit));
                  if (home != null) {
                    home.add(unit);
                  }
                });
          }
        });
    return defenders;
  }

  private Map<Territory, List<Unit>> sendIdleUnits(
      final Map<Territory, List<Unit>> defenders,
      final Set<Territory> captured,
      final Set<Unit> moved) {
    final Map<Territory, List<Unit>> result = new HashMap<>(defenders);
    for (final Map.Entry<Unit, Set<Territory>> entry : options.reach().entrySet()) {
      final Unit unit = entry.getKey();
      final Territory from = proData.getUnitTerritory(unit);
      if (moved.contains(unit)
          || Matches.unitIsAir().test(unit)
          || from.equals(proData.getMyCapital())
          || !result.containsKey(from)) {
        continue;
      }
      final Optional<Territory> to =
          entry.getValue().stream()
              .filter(captured::contains)
              .max(Comparator.comparingDouble(this::worth).thenComparing(Territory::getName));
      if (to.isPresent()) {
        final List<Unit> left = new ArrayList<>(result.get(from));
        left.remove(unit);
        result.put(from, left);
        final List<Unit> joined = new ArrayList<>(result.get(to.get()));
        joined.add(unit);
        result.put(to.get(), joined);
      }
    }
    return result;
  }

  private List<Map<Territory, List<Unit>>> findEnemyReach(final Set<Territory> captured) {
    final Set<Territory> targets = new HashSet<>(defendersAtHome.keySet());
    targets.addAll(captured);
    final ProTerritoryManager manager = new ProTerritoryManager(calc, proData);
    manager.populateEnemyAttackOptions(captured, targets);
    final ProOtherMoveOptions enemyOptions = manager.getEnemyAttackOptions();
    final List<Map<Territory, List<Unit>>> reach = new ArrayList<>();
    for (final GamePlayer enemy : ProUtils.getEnemyPlayersInTurnOrder(player)) {
      final Map<Territory, List<Unit>> reachOfEnemy = new HashMap<>();
      for (final Territory target : targets) {
        final Set<Unit> units = new HashSet<>();
        for (final ProTerritory enemyOption : enemyOptions.getAll(target)) {
          units.addAll(enemyOption.getMaxUnits());
          units.addAll(enemyOption.getMaxAmphibUnits());
        }
        units.removeIf(unit -> !unit.isOwnedBy(enemy) || Matches.unitIsInfrastructure().test(unit));
        if (!units.isEmpty()) {
          reachOfEnemy.put(target, inOrderOfCost(units));
        }
      }
      reach.add(reachOfEnemy);
    }
    return reach;
  }

  private static Map<Territory, List<Unit>> without(
      final Map<Territory, List<Unit>> reach, final Set<Unit> killed) {
    final Map<Territory, List<Unit>> result = new HashMap<>();
    reach.forEach(
        (t, units) ->
            result.put(t, CollectionUtils.getMatches(units, unit -> !killed.contains(unit))));
    return result;
  }

  private List<Unit> inOrderOfCost(final Collection<Unit> units) {
    final List<Unit> sorted = new ArrayList<>(units);
    sorted.sort(
        Comparator.comparingInt((Unit unit) -> proData.getUnitValue(unit.getType()))
            .thenComparing(Unit::getId));
    return sorted;
  }
}
