package games.strategy.triplea.ai.pro;

import games.strategy.engine.data.GameMap;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.GameState;
import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.triplea.ai.pro.data.ProPurchaseOption;
import games.strategy.triplea.ai.pro.util.ProBattleUtils;
import games.strategy.triplea.ai.pro.util.ProMatches;
import games.strategy.triplea.ai.pro.util.ProUtils;
import games.strategy.triplea.delegate.AbstractEndTurnDelegate;
import games.strategy.triplea.delegate.Matches;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.triplea.java.collections.CollectionUtils;

/**
 * The front of a factory as a queue: the nearest enemy land, {@code distance} territories away, and
 * the land units already on the board that can be there on the turn a fast unit bought now arrives,
 * {@code fastTurns} from now. A purchase adds to the wave of that turn (fast units) or to a later
 * one (slow units). The purchase is planned on the board after this turn's moves, so those units
 * walk only in the turns after it.
 *
 * @param slowMove the movement of the slowest land unit on sale; faster ones are fast
 * @param slow my slow units of that wave: the cover of its fast units
 * @param fast my fast land units of that wave
 * @param cantBeWon whether the enemy's units of that turn are stronger than ours and their owner
 *     earns more than we do
 */
record ProPurchaseQueue(
    GamePlayer player,
    int distance,
    int fastTurns,
    int slowMove,
    List<Unit> slow,
    List<Unit> fast,
    boolean cantBeWon) {

  // Land units walk at most this far to a front, as elsewhere in the purchase.
  private static final int MAX_DISTANCE = 9;

  /** The queue at {@code factory}'s front; none without fast units on sale or a land front. */
  static Optional<ProPurchaseQueue> find(
      final GameState data,
      final GamePlayer player,
      final Territory factory,
      final List<ProPurchaseOption> landOptions) {
    final int slowMove =
        landOptions.stream()
            .mapToInt(ProPurchaseOption::getMovement)
            .filter(move -> move > 0)
            .min()
            .orElse(0);
    final int fastMove =
        landOptions.stream().mapToInt(ProPurchaseOption::getMovement).max().orElse(0);
    if (fastMove <= slowMove) {
      return Optional.empty();
    }
    final GameMap map = data.getMap();
    for (int distance = 1; distance <= MAX_DISTANCE; distance++) {
      final Set<Territory> targets =
          new HashSet<>(
              CollectionUtils.getMatches(
                  map.getNeighbors(factory, distance, canWalk(player)),
                  Matches.isTerritoryEnemy(player)));
      if (targets.isEmpty()) {
        continue;
      }
      final int fastTurns = turnsToWalk(distance, fastMove);
      final List<Unit> wave = arriving(map, player, targets, fastTurns, fastMove);
      final List<Unit> mine = CollectionUtils.getMatches(wave, Matches.unitIsOwnedBy(player));
      final List<Unit> enemies = CollectionUtils.getMatches(wave, Matches.enemyUnit(player));
      final boolean enemyIsStronger =
          ProBattleUtils.estimateStrengthDifference(
                  targets.iterator().next(),
                  enemies,
                  CollectionUtils.getMatches(wave, Matches.isUnitAllied(player)))
              > 50;
      final Predicate<Unit> isSlow = u -> movement(u) <= slowMove;
      return Optional.of(
          new ProPurchaseQueue(
              player,
              distance,
              fastTurns,
              slowMove,
              CollectionUtils.getMatches(mine, isSlow),
              CollectionUtils.getMatches(mine, isSlow.negate()),
              enemyIsStronger
                  && mainOwner(enemies)
                      .filter(enemy -> income(data, enemy) > income(data, player))
                      .isPresent()));
    }
    return Optional.empty();
  }

  /**
   * How many more fast units the wave covers once {@code bought} is placed at the factory: each
   * needs a slow unit of its own. Slow units bought now count when they arrive in the same turn.
   */
  int fastRoom(final Collection<Unit> bought) {
    final boolean boughtSlowArrives = distance <= slowMove * fastTurns;
    return slow.size()
        + (boughtSlowArrives ? CollectionUtils.countMatches(bought, this::isSlowLand) : 0)
        - fast.size()
        - CollectionUtils.countMatches(bought, this::isFast);
  }

  /**
   * Whether one {@code current} unit of {@code bought} may become an {@code upgrade}: a fast unit
   * must leave the wave covered, and an attack-support unit must have a unit to support.
   */
  boolean allowsUpgrade(
      final Collection<Unit> bought,
      final ProPurchaseOption current,
      final ProPurchaseOption upgrade) {
    final List<Unit> after = new ArrayList<>(bought);
    after.removeAll(
        CollectionUtils.getNMatches(
            bought, current.getQuantity(), Matches.unitIsOfType(current.getUnitType())));
    after.addAll(upgrade.createTempUnits());
    if (isFast(upgrade)) {
      return fastRoom(after) >= 0;
    }
    final List<Unit> slowAfter = new ArrayList<>(slow);
    slowAfter.addAll(CollectionUtils.getMatches(after, this::isSlowLand));
    final int support = CollectionUtils.countMatches(slowAfter, this::isAttackSupport);
    return !isAttackSupport(upgrade.createTempUnits().getFirst())
        || support <= slowAfter.size() - support;
  }

  /** Whether {@code option} is a fast land unit or a plane: what needs cover at the front. */
  boolean isFast(final ProPurchaseOption option) {
    return option.isAir() || option.getMovement() > slowMove;
  }

  private boolean isFast(final Unit unit) {
    return Matches.unitIsAir().test(unit) || (isLandCombatUnit(unit) && movement(unit) > slowMove);
  }

  private boolean isSlowLand(final Unit unit) {
    return isLandCombatUnit(unit) && movement(unit) <= slowMove;
  }

  private boolean isAttackSupport(final Unit unit) {
    return !ProPurchaseAi.attackSupportRules(unit.getType(), player).isEmpty();
  }

  /**
   * The land units of any player that stand on {@code targets} or can walk there within {@code
   * turns} turns, each by its own movement, {@code maxMove} at most.
   */
  static List<Unit> arriving(
      final GameMap map,
      final GamePlayer player,
      final Set<Territory> targets,
      final int turns,
      final int maxMove) {
    final List<Unit> units = new ArrayList<>();
    final Set<Territory> seen = new HashSet<>();
    for (int walked = 0; walked <= maxMove * turns; walked++) {
      final int steps = walked;
      for (final Territory t :
          walked == 0 ? targets : map.getNeighbors(targets, walked, canWalk(player))) {
        if (seen.add(t)) {
          units.addAll(
              t.getMatches(
                  u -> isLandCombatUnit(u) && Math.min(movement(u), maxMove) * turns >= steps));
        }
      }
    }
    return units;
  }

  static int turnsToWalk(final int distance, final int movement) {
    return (distance + movement - 1) / movement;
  }

  /** Neutral land is no front and no way through, as for {@link ProPurchaseAi#landFront}. */
  static Predicate<Territory> canWalk(final GamePlayer player) {
    return ProMatches.territoryCanPotentiallyMoveLandUnits(player)
        .and(t -> !ProUtils.isNeutralLand(t));
  }

  private static boolean isLandCombatUnit(final Unit unit) {
    return Matches.unitIsLand().and(Matches.unitIsNotInfrastructure()).test(unit);
  }

  private static int movement(final Unit unit) {
    return unit.getUnitAttachment().getMovement(unit.getOwner());
  }

  /** The owner of most of {@code units}. */
  private static Optional<GamePlayer> mainOwner(final Collection<Unit> units) {
    return units.stream()
        .collect(Collectors.groupingBy(Unit::getOwner, Collectors.counting()))
        .entrySet()
        .stream()
        .max(Map.Entry.comparingByValue())
        .map(Map.Entry::getKey);
  }

  private static int income(final GameState data, final GamePlayer owner) {
    return AbstractEndTurnDelegate.getProduction(data.getMap().getTerritoriesOwnedBy(owner), data);
  }
}
