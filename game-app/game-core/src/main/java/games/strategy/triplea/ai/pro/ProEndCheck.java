package games.strategy.triplea.ai.pro;

import static java.util.function.Predicate.not;

import games.strategy.engine.data.Territory;
import games.strategy.engine.data.Unit;
import games.strategy.triplea.ai.pro.data.ProBattleResult;
import games.strategy.triplea.ai.pro.util.ProBattleUtils;
import games.strategy.triplea.ai.pro.util.ProOddsCalculator;
import games.strategy.triplea.delegate.Matches;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.function.BinaryOperator;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;
import org.triplea.java.collections.CollectionUtils;

/**
 * Checks where the units stand when the turn ends against the replies of the enemies, and moves the
 * units that the replies cost the most to where the enemies gain less.
 */
class ProEndCheck {
  /** Least gain, in TUV, of a change: above the sampling noise of most battles. */
  static final double MIN_GAIN = 2;

  /** Reply gain, in TUV, below which a territory stays as planned: such trades are common. */
  private static final double MIN_EXPOSURE = 4;

  private static final int MAX_DESTINATIONS = 12;
  private static final int MAX_SOURCES = 8;
  private static final Predicate<Unit> CAN_HOLD_LAND =
      Matches.unitIsLand().and(Matches.unitIsNotInfrastructure());

  /**
   * What the check works on.
   *
   * @param fixed the units that stay whatever the check does, by where they end the turn; has every
   *     land territory that the enemies may take
   * @param options where each unit that the check may move can end the turn
   * @param enemyReach per enemy in turn order, the units that can attack a territory, cheapest
   *     first
   * @param value how much the rest of the AI wants units in a territory
   * @param cost the TUV of a unit
   * @param fitsOnCarriers whether the planes among the units in a sea zone can land there
   */
  record Board(
      Map<Territory, List<Unit>> fixed,
      Map<Unit, Set<Territory>> options,
      List<Map<Territory, List<Unit>>> enemyReach,
      ToDoubleFunction<Territory> value,
      ToIntFunction<Unit> cost,
      BiPredicate<Territory, List<Unit>> fitsOnCarriers) {}

  private final Board board;
  private final List<ProEnemyReply.AttackEstimate> attackEstimates;
  private final Map<Map<Unit, Territory>, List<ProEnemyReply.Hit>> replies = new HashMap<>();

  /**
   * Creates a check in which each enemy attacks by the one of {@code attackEstimates} that gains it
   * the most.
   */
  ProEndCheck(final Board board, final List<ProEnemyReply.AttackEstimate> attackEstimates) {
    this.board = board;
    this.attackEstimates = attackEstimates;
  }

  /**
   * Estimates enemy attacks with the battle calculator, once with the fewest units that are enough,
   * which leaves units for other attacks, and once with all that can come.
   */
  static List<ProEnemyReply.AttackEstimate> estimateWith(
      final ProOddsCalculator calc, final ProData proData) {
    return List.of(
        (target, available, defenders) ->
            estimate(calc, proData, target, available, defenders, (enough, all) -> enough),
        (target, available, defenders) ->
            estimate(
                calc,
                proData,
                target,
                available,
                defenders,
                (enough, all) -> enough.isEmpty() ? enough : all));
  }

  /**
   * Only land can be captured. Defenders that submerge before the battle, as no destroyer can come,
   * neither fight nor die.
   *
   * @param chooseAttackers picks the attackers from those that are enough and all that can come
   */
  private static ProEnemyReply.Attack estimate(
      final ProOddsCalculator calc,
      final ProData proData,
      final Territory target,
      final List<Unit> available,
      final List<Unit> defenders,
      final BinaryOperator<List<Unit>> chooseAttackers) {
    final List<Unit> evaders =
        CollectionUtils.getMatches(
            defenders,
            unit ->
                ProOddsCalculator.canSubmergeBeforeBattle(
                    proData.getData(), available, List.of(unit)));
    final List<Unit> fighting = CollectionUtils.getMatches(defenders, not(evaders::contains));
    final List<Unit> attackers =
        chooseAttackers.apply(findEnough(target, available, fighting), available);
    if (attackers.isEmpty() || (target.isWater() && fighting.isEmpty())) {
      return new ProEnemyReply.Attack(0, false, List.of(), defenders);
    }
    final ProBattleResult result =
        calc.calculateBattleResults(proData, target, attackers, fighting, List.of());
    final double capture = target.isWater() ? 0 : result.getCapturePercentage() / 100;
    final List<Unit> defendersLeft = new ArrayList<>(result.getAverageDefendersRemaining());
    defendersLeft.addAll(evaders);
    return new ProEnemyReply.Attack(
        result.getTuvSwing()
            + capture * ProCombatMoveAi.tradedTerritoryWorth(target, proData.getData()),
        capture > 0.5,
        attackers,
        defendersLeft);
  }

  private static List<Unit> findEnough(
      final Territory target, final List<Unit> available, final List<Unit> defenders) {
    final List<Unit> enough =
        ProPlanScorer.findEnough(target, available, defenders, ProPlanScorer.ENOUGH_STRENGTH);
    return enough.isEmpty()
        ? ProPlanScorer.findEnough(target, available, defenders, ProPlanScorer.HOPELESS_STRENGTH)
        : enough;
  }

  /**
   * Changes where the units of {@code planned} end the turn for as long as the enemies gain at
   * least {@link #MIN_GAIN} less, until {@code budget} positions are scored or {@code time} is up.
   */
  Map<Unit, Territory> improve(
      final Map<Unit, Territory> planned, final int budget, final Duration time) {
    final long startTime = System.nanoTime();
    return ProPlanSearch.improve(
        planned,
        MIN_GAIN,
        this::findChanges,
        plan -> -findGain(plan),
        () -> replies.size() < budget && System.nanoTime() - startTime < time.toNanos());
  }

  /** What the enemies gain, in TUV, when the units of {@code plan} end the turn where it says. */
  double findGain(final Map<Unit, Territory> plan) {
    return sumGain(findReply(plan));
  }

  private static double sumGain(final List<ProEnemyReply.Hit> hits) {
    return hits.stream().mapToDouble(hit -> hit.attack().gain()).sum();
  }

  int countScoredPositions() {
    return replies.size();
  }

  /** The attacks that the enemies make when the units of {@code plan} end where it says. */
  List<ProEnemyReply.Hit> findReply(final Map<Unit, Territory> plan) {
    return replies.computeIfAbsent(plan, key -> findHits(findPosition(plan)));
  }

  private List<ProEnemyReply.Hit> findHits(final Map<Territory, List<Unit>> position) {
    final Map<Territory, List<Unit>> defenders = new HashMap<>(position);
    final List<ProEnemyReply.Hit> hits = new ArrayList<>();
    for (final Map<Territory, List<Unit>> reach : board.enemyReach()) {
      final List<ProEnemyReply.Hit> best =
          attackEstimates.stream()
              .map(estimate -> ProEnemyReply.findHits(List.of(reach), defenders, estimate))
              .max(Comparator.comparingDouble(ProEndCheck::sumGain))
              .orElse(List.of());
      for (final ProEnemyReply.Hit hit : best) {
        if (hit.attack().captures()) {
          defenders.remove(hit.target());
        } else {
          defenders.put(hit.target(), hit.attack().defendersLeft());
        }
      }
      hits.addAll(best);
    }
    return hits;
  }

  /** Who stands where; lists are in a fixed order so that equal battles are simulated once. */
  private Map<Territory, List<Unit>> findPosition(final Map<Unit, Territory> plan) {
    final Map<Territory, List<Unit>> position = new HashMap<>();
    board.fixed().forEach((t, units) -> position.put(t, new ArrayList<>(units)));
    for (final Unit unit : inOrder(plan.keySet())) {
      position.computeIfAbsent(plan.get(unit), t -> new ArrayList<>()).add(unit);
    }
    position.entrySet().removeIf(entry -> entry.getKey().isWater() && entry.getValue().isEmpty());
    return position;
  }

  /** The changes for the territory that the reply hits hardest, then for the next. */
  private List<Map<Unit, Territory>> findChanges(final Map<Unit, Territory> plan) {
    final Map<Territory, Double> exposure = new HashMap<>();
    findReply(plan).forEach(hit -> exposure.merge(hit.target(), hit.attack().gain(), Double::sum));
    final Map<Territory, List<Unit>> position = findPosition(plan);
    return exposure.entrySet().stream()
        .filter(entry -> entry.getValue() >= MIN_EXPOSURE)
        .sorted(
            Comparator.comparingDouble((Map.Entry<Territory, Double> entry) -> -entry.getValue())
                .thenComparing(entry -> entry.getKey().getName()))
        .flatMap(entry -> findChangesAt(entry.getKey(), plan, position).stream())
        .toList();
  }

  private List<Map<Unit, Territory>> findChangesAt(
      final Territory spot,
      final Map<Unit, Territory> plan,
      final Map<Territory, List<Unit>> position) {
    final List<Unit> there =
        CollectionUtils.getMatches(
            position.getOrDefault(spot, List.of()), Matches.unitIsNotInfrastructure());
    // One cheap unit that holds a territory is a fair trade
    if (there.size() < 2 && there.stream().noneMatch(ProEndCheck::isValuable)) {
      return List.of();
    }
    final List<Unit> movable =
        CollectionUtils.getMatches(inOrder(plan.keySet()), unit -> plan.get(unit).equals(spot));
    final Set<List<Unit>> groups = new LinkedHashSet<>();
    groups.add(CollectionUtils.getMatches(movable, ProEndCheck::isValuable));
    groups.add(withoutHolder(spot, movable, there));
    groups.add(CollectionUtils.getMatches(movable, Matches.unitIsAir()));
    final List<Map<Unit, Territory>> changes = new ArrayList<>();
    for (final List<Unit> group : groups) {
      changes.addAll(findMoves(group, spot, plan, position));
    }
    changes.addAll(findCover(spot, plan, position));
    return changes;
  }

  private static boolean isValuable(final Unit unit) {
    return !Matches.unitIsLand().test(unit)
        || unit.getUnitAttachment().getMovement(unit.getOwner()) >= 2;
  }

  /** {@code leaving} without its cheapest land unit, where no other would stay to hold the land. */
  private List<Unit> withoutHolder(
      final Territory t, final List<Unit> leaving, final Collection<Unit> there) {
    if (t.isWater() || there.stream().anyMatch(CAN_HOLD_LAND.and(not(leaving::contains)))) {
      return leaving;
    }
    return leaving.stream()
        .filter(CAN_HOLD_LAND)
        .min(Comparator.comparingInt(board.cost()).thenComparing(Unit::getId))
        .map(holder -> CollectionUtils.getMatches(leaving, not(holder::equals)))
        .orElse(leaving);
  }

  /**
   * Moves of {@code group} away from {@code from}: to where most of it can go, then to the most
   * valued territory that no enemy can attack with a chance, then to where the enemies are weakest.
   */
  private List<Map<Unit, Territory>> findMoves(
      final List<Unit> group,
      final Territory from,
      final Map<Unit, Territory> plan,
      final Map<Territory, List<Unit>> position) {
    final Set<Territory> destinations = new TreeSet<>(Comparator.comparing(Territory::getName));
    group.forEach(unit -> destinations.addAll(board.options().get(unit)));
    destinations.remove(from);
    final Map<Territory, List<Unit>> movers = new HashMap<>();
    final Map<Territory, Double> ranks = new HashMap<>();
    for (final Territory to : destinations) {
      movers.put(to, CollectionUtils.getMatches(group, unit -> canEndIn(unit, to)));
      final List<Unit> defenders = new ArrayList<>(position.getOrDefault(to, List.of()));
      defenders.addAll(movers.get(to));
      final double threat = findThreat(to, defenders);
      ranks.put(
          to, threat < ProPlanScorer.HOPELESS_STRENGTH ? -board.value().applyAsDouble(to) : threat);
    }
    return destinations.stream()
        .sorted(
            Comparator.comparingInt((Territory to) -> -movers.get(to).size())
                .thenComparingDouble(ranks::get))
        .limit(MAX_DESTINATIONS)
        .filter(to -> isAllowed(move(plan, movers.get(to), to), from, to))
        .map(to -> move(plan, movers.get(to), to))
        .toList();
  }

  /** Moves of units that are planned for elsewhere to {@code spot}, the largest groups first. */
  private List<Map<Unit, Territory>> findCover(
      final Territory spot,
      final Map<Unit, Territory> plan,
      final Map<Territory, List<Unit>> position) {
    final Map<Territory, List<Unit>> helpers = new HashMap<>();
    for (final Unit unit : inOrder(plan.keySet())) {
      final Territory from = plan.get(unit);
      if (!from.equals(spot)
          && canEndIn(unit, spot)
          && Matches.unitIsLand().test(unit) != spot.isWater()) {
        helpers.computeIfAbsent(from, t -> new ArrayList<>()).add(unit);
      }
    }
    helpers.replaceAll((from, group) -> withoutHolder(from, group, position.get(from)));
    return helpers.entrySet().stream()
        .filter(entry -> !entry.getValue().isEmpty())
        .sorted(
            Comparator.comparingInt(
                    (Map.Entry<Territory, List<Unit>> entry) ->
                        -entry.getValue().stream().mapToInt(board.cost()).sum())
                .thenComparing(entry -> entry.getKey().getName()))
        .limit(MAX_SOURCES)
        .filter(entry -> isAllowed(move(plan, entry.getValue(), spot), entry.getKey(), spot))
        .map(entry -> move(plan, entry.getValue(), spot))
        .toList();
  }

  private boolean canEndIn(final Unit unit, final Territory t) {
    return board.options().get(unit).contains(t);
  }

  /** How far the strongest enemy out-strengthens {@code defenders}, see {@link ProBattleUtils}. */
  private double findThreat(final Territory t, final List<Unit> defenders) {
    return board.enemyReach().stream()
        .filter(reach -> reach.containsKey(t))
        .mapToDouble(reach -> ProBattleUtils.estimateStrengthDifference(t, reach.get(t), defenders))
        .max()
        .orElse(0);
  }

  private static Map<Unit, Territory> move(
      final Map<Unit, Territory> plan, final List<Unit> units, final Territory to) {
    final Map<Unit, Territory> change = new HashMap<>(plan);
    units.forEach(unit -> change.put(unit, to));
    return change;
  }

  /** Whether the planes fit on the carriers where {@code change} moves units from and to. */
  private boolean isAllowed(
      final Map<Unit, Territory> change, final Territory from, final Territory to) {
    final Map<Territory, List<Unit>> position = findPosition(change);
    return Stream.of(from, to)
        .filter(Territory::isWater)
        .allMatch(
            zone -> board.fitsOnCarriers().test(zone, position.getOrDefault(zone, List.of())));
  }

  static List<Unit> inOrder(final Collection<Unit> units) {
    final List<Unit> sorted = new ArrayList<>(units);
    sorted.sort(Comparator.comparing(Unit::getId));
    return sorted;
  }
}
