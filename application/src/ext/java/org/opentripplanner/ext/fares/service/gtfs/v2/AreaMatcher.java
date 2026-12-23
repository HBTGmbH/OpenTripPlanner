package org.opentripplanner.ext.fares.service.gtfs.v2;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.ext.fares.model.FareLegRule;
import org.opentripplanner.transit.model.site.StopLocation;

/**
 * Matches the GTFS fares column from_area_id and to_area_id, and the is_bidirectional extension of
 * the area set predicates proposal.
 */
class AreaMatcher {

  private final RulePriorityMatcher priorityMatcher;
  private final Multimap<FeedScopedId, FeedScopedId> stopAreas;
  private final Set<FeedScopedId> fromAreasWithRules;
  private final Set<FeedScopedId> toAreasWithRules;

  AreaMatcher(
    RulePriorityMatcher priorityMatcher,
    Collection<FareLegRule> rules,
    Multimap<FeedScopedId, FeedScopedId> stopAreas
  ) {
    this.priorityMatcher = priorityMatcher;
    this.stopAreas = ImmutableMultimap.copyOf(stopAreas);
    this.fromAreasWithRules = findAreasWithRules(
      rules,
      FareLegRule::fromAreaId,
      FareLegRule::toAreaId
    );
    this.toAreasWithRules = findAreasWithRules(
      rules,
      FareLegRule::toAreaId,
      FareLegRule::fromAreaId
    );
  }

  /**
   * Does the leg from {@code from} to {@code to} match the rule's from and to area? A
   * bidirectional rule also matches the opposite direction.
   */
  boolean matchesAreas(StopLocation from, StopLocation to, FareLegRule rule) {
    return (
      matchesInDirection(from, to, rule) ||
      (rule.isBidirectional() && matchesInDirection(to, from, rule))
    );
  }

  private boolean matchesInDirection(StopLocation from, StopLocation to, FareLegRule rule) {
    return (
      matches(from, rule.fromAreaId(), fromAreasWithRules) &&
      matches(to, rule.toAreaId(), toAreasWithRules)
    );
  }

  private boolean matches(
    StopLocation stop,
    FeedScopedId areaId,
    Set<FeedScopedId> areasWithRules
  ) {
    var stopAreas = this.stopAreas.get(stop.getId());
    if (priorityMatcher.feedContainsRulePriority(stop.getId().getFeedId())) {
      return areaId == null || stopAreas.contains(areaId);
    } else {
      return (
        (isNull(areaId) && stopAreas.stream().noneMatch(areasWithRules::contains)) ||
        (nonNull(areaId) && stopAreas.contains(areaId))
      );
    }
  }

  /**
   * The areas that rules use in one position. A bidirectional rule also uses its other area in
   * that position.
   */
  private static Set<FeedScopedId> findAreasWithRules(
    Collection<FareLegRule> legRules,
    Function<FareLegRule, FeedScopedId> getArea,
    Function<FareLegRule, FeedScopedId> getOppositeArea
  ) {
    return legRules
      .stream()
      .flatMap(r ->
        r.isBidirectional()
          ? Stream.of(getArea.apply(r), getOppositeArea.apply(r))
          : Stream.of(getArea.apply(r))
      )
      .filter(Objects::nonNull)
      .collect(Collectors.toSet());
  }
}
