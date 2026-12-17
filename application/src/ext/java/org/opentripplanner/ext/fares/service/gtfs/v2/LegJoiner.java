package org.opentripplanner.ext.fares.service.gtfs.v2;

import com.google.common.collect.ImmutableListMultimap;
import com.google.common.collect.Multimaps;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.ext.fares.model.FareLegJoinRule;
import org.opentripplanner.model.plan.TransitLeg;
import org.opentripplanner.transit.model.site.StopLocation;

/**
 * Joins consecutive transit legs into effective fare legs according to
 * {@code fare_leg_join_rules.txt}. A chain of transfers that each match a join rule becomes one
 * effective fare leg.
 */
class LegJoiner implements Serializable {

  private final ImmutableListMultimap<FeedScopedId, FareLegJoinRule> rulesByFromNetwork;

  LegJoiner(Collection<FareLegJoinRule> rules) {
    this.rulesByFromNetwork = Multimaps.index(rules, FareLegJoinRule::fromNetworkId);
  }

  List<EffectiveFareLeg> join(List<TransitLeg> legs) {
    var result = new ArrayList<EffectiveFareLeg>();
    if (legs.isEmpty()) {
      return result;
    }
    var current = new ArrayList<TransitLeg>();
    current.add(legs.getFirst());
    for (var leg : legs.subList(1, legs.size())) {
      if (joins(current.getLast(), leg)) {
        current.add(leg);
      } else {
        result.add(EffectiveFareLeg.of(current));
        current = new ArrayList<>();
        current.add(leg);
      }
    }
    result.add(EffectiveFareLeg.of(current));
    return result;
  }

  /**
   * Does a join rule match the transfer from {@code from} to {@code to}?
   */
  boolean joins(TransitLeg from, TransitLeg to) {
    if (rulesByFromNetwork.isEmpty()) {
      return false;
    }
    var toNetworks = EffectiveFareLeg.networkIds(to);
    return EffectiveFareLeg.networkIds(from)
      .stream()
      .flatMap(network -> rulesByFromNetwork.get(network).stream())
      .anyMatch(rule -> toNetworks.contains(rule.toNetworkId()) && stopsMatch(rule, from, to));
  }

  private static boolean stopsMatch(FareLegJoinRule rule, TransitLeg from, TransitLeg to) {
    var alight = from.to().stop;
    var board = to.from().stop;
    if (rule.fromStopId() == null) {
      return stationId(alight).equals(stationId(board));
    }
    return isStopOrStation(alight, rule.fromStopId()) && isStopOrStation(board, rule.toStopId());
  }

  private static boolean isStopOrStation(StopLocation stop, FeedScopedId id) {
    return stop.getId().equals(id) || stationId(stop).equals(id);
  }

  /**
   * The id of the stop's station, or of the stop itself if it is not part of a station.
   */
  private static FeedScopedId stationId(StopLocation stop) {
    var station = stop.getParentStation();
    return station == null ? stop.getId() : station.getId();
  }
}
