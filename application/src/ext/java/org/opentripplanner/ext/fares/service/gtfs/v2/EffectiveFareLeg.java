package org.opentripplanner.ext.fares.service.gtfs.v2;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.model.plan.TransitLeg;
import org.opentripplanner.transit.model.framework.AbstractTransitEntity;
import org.opentripplanner.transit.model.site.StopLocation;

/**
 * One or more consecutive transit legs that are priced as one leg. {@code fare_leg_join_rules.txt}
 * joins legs into an effective fare leg; a leg that is not joined is an effective fare leg of its
 * own.
 * <p>
 * As the GTFS reference defines it, the first leg determines the departure area and time and the
 * last leg the arrival area and time, and a rule's {@code network_id} must be the network of every
 * leg.
 */
final class EffectiveFareLeg {

  private final List<TransitLeg> legs;

  private EffectiveFareLeg(List<TransitLeg> legs) {
    if (legs.isEmpty()) {
      throw new IllegalArgumentException("An effective fare leg needs at least one leg");
    }
    this.legs = List.copyOf(legs);
  }

  static EffectiveFareLeg of(TransitLeg leg) {
    return new EffectiveFareLeg(List.of(leg));
  }

  static EffectiveFareLeg of(List<TransitLeg> legs) {
    return new EffectiveFareLeg(legs);
  }

  List<TransitLeg> legs() {
    return legs;
  }

  TransitLeg first() {
    return legs.getFirst();
  }

  TransitLeg last() {
    return legs.getLast();
  }

  String feedId() {
    return first().agency().getId().getFeedId();
  }

  StopLocation fromStop() {
    return first().from().stop;
  }

  StopLocation toStop() {
    return last().to().stop;
  }

  ZonedDateTime scheduledStartTime() {
    return first().start().scheduledTime();
  }

  ZonedDateTime scheduledEndTime() {
    return last().end().scheduledTime();
  }

  ZonedDateTime startTime() {
    return first().startTime();
  }

  /**
   * All stops of all legs, in order. The stops of a transfer appear once for each leg.
   */
  List<StopLocation> stops() {
    var stops = new ArrayList<StopLocation>();
    for (var leg : legs) {
      stops.add(leg.from().stop);
      var intermediate = leg.listIntermediateStops();
      if (intermediate != null) {
        intermediate.forEach(arrival -> stops.add(arrival.place.stop));
      }
      stops.add(leg.to().stop);
    }
    return stops;
  }

  /**
   * The number of stops the legs travel, not counting the boarding stop of each leg.
   */
  int numberOfStopsTravelled() {
    return legs
      .stream()
      .mapToInt(leg -> {
        var intermediate = leg.listIntermediateStops();
        return (intermediate == null ? 0 : intermediate.size()) + 1;
      })
      .sum();
  }

  /**
   * The networks that all legs belong to. The set allows {@code contains(null)}.
   */
  Set<FeedScopedId> networkIds() {
    Set<FeedScopedId> common = null;
    for (var leg : legs) {
      var networks = networkIds(leg);
      if (common == null) {
        common = new HashSet<>(networks);
      } else {
        common.retainAll(networks);
      }
    }
    return Collections.unmodifiableSet(common);
  }

  static Set<FeedScopedId> networkIds(TransitLeg leg) {
    return leg
      .route()
      .getGroupsOfRoutes()
      .stream()
      .map(AbstractTransitEntity::getId)
      .filter(Objects::nonNull)
      .collect(Collectors.toCollection(HashSet::new));
  }
}
