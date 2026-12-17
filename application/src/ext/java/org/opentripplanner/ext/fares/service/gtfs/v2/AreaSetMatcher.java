package org.opentripplanner.ext.fares.service.gtfs.v2;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.ext.fares.model.AreaSet;
import org.opentripplanner.ext.fares.model.AreaSetConditions;
import org.opentripplanner.ext.fares.model.FareLegRule;
import org.opentripplanner.model.plan.TransitLeg;
import org.opentripplanner.transit.model.site.StopLocation;

/**
 * Matches the area set predicates of the
 * <a href="https://docs.google.com/document/d/1aF7huR6f_Dw-6Cxnu6QFBKfjEoDmPJcwOLk2nv2KVHM">
 * GTFS-Fares v2 area set predicates proposal</a> against all the stops of a leg.
 */
class AreaSetMatcher {

  private final Multimap<FeedScopedId, FeedScopedId> stopAreas;

  AreaSetMatcher(Multimap<FeedScopedId, FeedScopedId> stopAreas) {
    this.stopAreas = ImmutableMultimap.copyOf(stopAreas);
  }

  boolean matches(TransitLeg leg, FareLegRule rule) {
    var conditions = rule.areaSetConditions();
    if (conditions.isEmpty()) {
      return true;
    }
    var stops = stops(leg);
    var visited = new HashSet<FeedScopedId>();
    stops.forEach(s -> visited.addAll(stopAreas.get(s.getId())));
    return matches(conditions, stops, visited);
  }

  private boolean matches(
    AreaSetConditions c,
    List<StopLocation> stops,
    Set<FeedScopedId> visited
  ) {
    return (
      (c.contains() == null || visited.containsAll(c.contains().areas())) &&
      (c.containsAnyOf() == null || visitsOneOfEachGroup(c.containsAnyOf(), visited)) &&
      (c.containedBy() == null || allStopsIn(c.containedBy(), stops)) &&
      (c.disjoint() == null || !c.disjoint().containsAnyOf(visited)) &&
      (c.containsExactly() == null || c.containsExactly().areas().equals(visited)) &&
      (c.maxAreaCount() == null || c.areaCountAreaSet().countMembers(visited) <= c.maxAreaCount())
    );
  }

  private static boolean visitsOneOfEachGroup(AreaSet set, Set<FeedScopedId> visited) {
    return set
      .anyOfGroups()
      .stream()
      .allMatch(group -> group.stream().anyMatch(visited::contains));
  }

  private boolean allStopsIn(AreaSet set, Collection<StopLocation> stops) {
    return stops.stream().allMatch(s -> set.containsAnyOf(stopAreas.get(s.getId())));
  }

  private static List<StopLocation> stops(TransitLeg leg) {
    var intermediate = leg.listIntermediateStops();
    var between =
      intermediate == null
        ? Stream.<StopLocation>empty()
        : intermediate.stream().map(arrival -> arrival.place.stop);
    return Stream.of(Stream.of(leg.from().stop), between, Stream.of(leg.to().stop))
      .flatMap(s -> s)
      .toList();
  }
}
