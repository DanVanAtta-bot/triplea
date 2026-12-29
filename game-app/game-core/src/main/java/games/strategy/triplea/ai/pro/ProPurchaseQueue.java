package games.strategy.triplea.ai.pro;

import games.strategy.engine.data.GameMap;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.GameState;
import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.engine.data.UnitType;
import games.strategy.triplea.ai.pro.data.ProPurchaseOption;
import games.strategy.triplea.ai.pro.util.ProMatches;
import games.strategy.triplea.ai.pro.util.ProUtils;
import games.strategy.triplea.delegate.Matches;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import org.triplea.java.collections.CollectionUtils;

/**
 * The front of a factory as a queue: the nearest enemy land, {@code distance} territories away, and
 * the land units already on the board that can stand next to it on the turn a fast unit bought now
 * gets there, {@code fastTurns} from now: the forward stack and what joins it in time. A purchase
 * adds to the wave of that turn or to a later one. The purchase is planned on the board after this
 * turn's moves, so those units walk only in the turns after it.
 *
 * @param slowMove the movement of the slowest land unit on sale; faster ones are fast
 * @param slow my slow units of that wave: the cover of its fast units
 * @param fast my fast land units of that wave
 */
record ProPurchaseQueue(
    int distance, int fastTurns, int slowMove, List<Unit> slow, List<Unit> fast) {

  // Land units walk at most this far to a front, as elsewhere in the purchase.
  private static final int MAX_DISTANCE = 9;

  // The balanced army: one other slow unit per this many of the cheapest hit points.
  private static final int FODDER_PER_SUPPORT = 3;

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
      final int fastTurns = turnsToWalk(distance - 1, fastMove);
      final List<Unit> mine =
          CollectionUtils.getMatches(
              arriving(map, player, targets, fastTurns, fastMove, 1),
              Matches.unitIsOwnedBy(player));
      final Predicate<Unit> isSlow = u -> movement(u) <= slowMove;
      return Optional.of(
          new ProPurchaseQueue(
              distance,
              fastTurns,
              slowMove,
              CollectionUtils.getMatches(mine, isSlow),
              CollectionUtils.getMatches(mine, isSlow.negate())));
    }
    return Optional.empty();
  }

  /**
   * How many more fast land units the wave covers once {@code bought} is placed at the factory:
   * each needs a slow unit of its own. Slow units bought now count when they arrive in the same
   * turn.
   */
  int fastRoom(final Collection<Unit> bought) {
    final boolean boughtSlowArrives = distance - 1 <= slowMove * fastTurns;
    final Predicate<Unit> isSlow = u -> movement(u) <= slowMove;
    return slow.size()
        + (boughtSlowArrives
            ? CollectionUtils.countMatches(bought, isSlow.and(ProPurchaseQueue::isLandCombatUnit))
            : 0)
        - fast.size()
        - CollectionUtils.countMatches(
            bought, isSlow.negate().and(ProPurchaseQueue::isLandCombatUnit));
  }

  /**
   * How many more slow land units other than {@code fodder} a shut cap takes at the factory: one
   * per three {@code fodder} units of {@code bought}, the balanced-army ratio.
   */
  int supportRoom(final Collection<Unit> bought, final UnitType fodder) {
    final Predicate<Unit> isFodder = Matches.unitIsOfType(fodder);
    final Predicate<Unit> isSlowLand = u -> isLandCombatUnit(u) && movement(u) <= slowMove;
    return CollectionUtils.countMatches(bought, isFodder) / FODDER_PER_SUPPORT
        - CollectionUtils.countMatches(bought, isSlowLand.and(isFodder.negate()));
  }

  /** Whether a fast land unit in place of one {@code current} unit of {@code bought} is covered. */
  boolean coversFastUnitInsteadOf(final Collection<Unit> bought, final ProPurchaseOption current) {
    return fastRoom(without(bought, current)) >= 1;
  }

  /**
   * Whether, with the cap shut, one {@code current} unit of {@code bought} may become an {@code
   * upgrade}: a slow land unit that the balanced-army ratio has room for, or a plane that takes no
   * cover from the fast units bought with it.
   */
  boolean fitsShutCap(
      final Collection<Unit> bought,
      final ProPurchaseOption current,
      final ProPurchaseOption upgrade,
      final UnitType fodder) {
    final List<Unit> after = without(bought, current);
    if (upgrade.isAir()) {
      return uncovered(after) <= uncovered(bought);
    }
    after.addAll(upgrade.createTempUnits());
    return !isFast(upgrade) && supportRoom(after, fodder) >= 0;
  }

  /** How many fast land units of {@code bought} lack cover: the shortage beyond the wave's own. */
  private int uncovered(final Collection<Unit> bought) {
    return Math.max(0, -fastRoom(bought) - Math.max(0, fast.size() - slow.size()));
  }

  private static List<Unit> without(
      final Collection<Unit> bought, final ProPurchaseOption current) {
    final List<Unit> rest = new ArrayList<>(bought);
    rest.removeAll(
        CollectionUtils.getNMatches(
            bought, current.getQuantity(), Matches.unitIsOfType(current.getUnitType())));
    return rest;
  }

  /** Whether {@code option} is a land unit faster than the slowest: what needs cover. */
  boolean isFast(final ProPurchaseOption option) {
    return !option.isAir() && option.getMovement() > slowMove;
  }

  /**
   * The land units of any player that stand on {@code targets} or can walk to within {@code
   * stopShort} territories of them in {@code turns} turns, each by its own movement, {@code
   * maxMove} at most.
   */
  static List<Unit> arriving(
      final GameMap map,
      final GamePlayer player,
      final Set<Territory> targets,
      final int turns,
      final int maxMove,
      final int stopShort) {
    final List<Unit> units = new ArrayList<>();
    final Set<Territory> seen = new HashSet<>();
    for (int walked = 0; walked <= maxMove * turns + stopShort; walked++) {
      final int steps = walked;
      for (final Territory t :
          walked == 0 ? targets : map.getNeighbors(targets, walked, canWalk(player))) {
        if (seen.add(t)) {
          units.addAll(
              t.getMatches(
                  u ->
                      isLandCombatUnit(u)
                          && Math.min(movement(u), maxMove) * turns + stopShort >= steps));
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
}
