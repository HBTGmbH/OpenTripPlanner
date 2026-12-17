package org.opentripplanner.ext.fares.service.gtfs.v2;

import static com.google.common.truth.Truth.assertThat;
import static org.opentripplanner.core.model.id.FeedScopedIdForTestFactory.id;
import static org.opentripplanner.model.plan.TestItineraryBuilder.newItinerary;

import com.google.common.collect.ImmutableMultimap;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.ext.fares.model.AreaSet;
import org.opentripplanner.ext.fares.model.AreaSetConditions;
import org.opentripplanner.ext.fares.model.FareLegJoinRule;
import org.opentripplanner.ext.fares.model.FareLegRule;
import org.opentripplanner.ext.fares.model.FareLegRuleBuilder;
import org.opentripplanner.model.fare.FareOffer;
import org.opentripplanner.model.fare.FareProduct;
import org.opentripplanner.model.plan.Itinerary;
import org.opentripplanner.model.plan.Place;
import org.opentripplanner.model.plan.PlanTestConstants;
import org.opentripplanner.model.plan.TransitLeg;
import org.opentripplanner.transit.model._data.TransitRepositoryForTest;
import org.opentripplanner.transit.model.basic.Money;
import org.opentripplanner.transit.model.network.GroupOfRoutes;
import org.opentripplanner.transit.model.network.Route;
import org.opentripplanner.transit.model.site.Station;

/**
 * Legs that {@code fare_leg_join_rules.txt} joins are priced as one effective fare leg.
 */
class JoinRulesTest implements PlanTestConstants {

  private static final TransitRepositoryForTest MODEL = TransitRepositoryForTest.of();

  private static final GroupOfRoutes NETWORK_RAIL = GroupOfRoutes.of(id("rail")).build();
  private static final GroupOfRoutes NETWORK_BUS = GroupOfRoutes.of(id("bus")).build();
  private static final Route RAIL = TransitRepositoryForTest.route("rail")
    .withGroupOfRoutes(List.of(NETWORK_RAIL))
    .build();
  private static final Route BUS = TransitRepositoryForTest.route("bus")
    .withGroupOfRoutes(List.of(NETWORK_BUS))
    .build();

  private static final FeedScopedId ZONE_A = id("zone-a");
  private static final FeedScopedId ZONE_B = id("zone-b");
  private static final FeedScopedId ZONE_C = id("zone-c");

  private static final Station STATION_B = MODEL.station("station-b").build();
  private static final Place STOP_A = place("a", null);
  private static final Place STOP_B1 = place("b1", STATION_B);
  private static final Place STOP_B2 = place("b2", STATION_B);
  private static final Place STOP_B_BUS = place("b-bus", null);
  private static final Place STOP_C = place("c", null);

  private static final ImmutableMultimap<FeedScopedId, FeedScopedId> STOP_AREAS =
    ImmutableMultimap.<FeedScopedId, FeedScopedId>builder()
      .put(STOP_A.stop.getId(), ZONE_A)
      .put(STOP_B1.stop.getId(), ZONE_B)
      .put(STOP_B2.stop.getId(), ZONE_B)
      .put(STOP_B_BUS.stop.getId(), ZONE_B)
      .put(STOP_C.stop.getId(), ZONE_C)
      .build();

  private static final FareProduct ONE_ZONE = product("one-zone", 2);
  private static final FareProduct TWO_ZONES = product("two-zones", 5);
  private static final FareProduct TWO_ZONES_VIA_B = product("two-zones-via-b", 4);
  private static final FareProduct ANY_NETWORK = product("any-network", 6);

  private static final List<FareLegRule> LEG_RULES = List.of(
    rule("a-b", ONE_ZONE, ZONE_A, ZONE_B).withNetworkId(NETWORK_RAIL.getId()).build(),
    rule("b-c", ONE_ZONE, ZONE_B, ZONE_C).withNetworkId(NETWORK_RAIL.getId()).build(),
    rule("a-c", TWO_ZONES, ZONE_A, ZONE_C).withNetworkId(NETWORK_RAIL.getId()).build(),
    rule("a-c-any-network", ANY_NETWORK, ZONE_A, ZONE_C).build()
  );

  private static final FareLegJoinRule RAIL_AT_SAME_STATION = new FareLegJoinRule(
    NETWORK_RAIL.getId(),
    NETWORK_RAIL.getId(),
    null,
    null
  );

  @Test
  void withoutJoinRuleEachLegIsPricedOnItsOwn() {
    var itinerary = newItinerary(STOP_A, 0)
      .bus(RAIL, 1, 0, 10, STOP_B1)
      .bus(RAIL, 2, 15, 25, STOP_C)
      .build();

    var result = service().calculateFares(itinerary);

    assertThat(result.offersForLeg(leg(itinerary, 0))).containsExactly(
      offer(itinerary, 0, ONE_ZONE)
    );
    assertThat(result.offersForLeg(leg(itinerary, 1))).containsExactly(
      offer(itinerary, 1, ONE_ZONE)
    );
  }

  @Test
  void joinAtSameStop() {
    var itinerary = newItinerary(STOP_A, 0)
      .bus(RAIL, 1, 0, 10, STOP_B1)
      .bus(RAIL, 2, 15, 25, STOP_C)
      .build();

    assertPricedAsOneLeg(service(RAIL_AT_SAME_STATION), itinerary, TWO_ZONES);
  }

  @Test
  void joinAtSameStation() {
    var itinerary = newItinerary(STOP_A, 0)
      .bus(RAIL, 1, 0, 10, STOP_B1)
      .walk(2, STOP_B2)
      .bus(RAIL, 2, 15, 25, STOP_C)
      .build();

    assertPricedAsOneLeg(service(RAIL_AT_SAME_STATION), itinerary, TWO_ZONES);
  }

  @Test
  void noJoinAtDifferentStationsWithoutStopIds() {
    var itinerary = newItinerary(STOP_A, 0)
      .bus(RAIL, 1, 0, 10, STOP_B1)
      .walk(2, STOP_B_BUS)
      .bus(RAIL, 2, 15, 25, STOP_C)
      .build();

    var result = service(RAIL_AT_SAME_STATION).calculateFares(itinerary);

    assertThat(result.offersForLeg(itinerary.listTransitLegs().getLast())).containsExactly(
      FareOffer.of(itinerary.listTransitLegs().getLast().startTime(), ONE_ZONE)
    );
  }

  @Test
  void joinBetweenStopsOfARule() {
    var itinerary = newItinerary(STOP_A, 0)
      .bus(RAIL, 1, 0, 10, STOP_B1)
      .walk(2, STOP_B_BUS)
      .bus(RAIL, 2, 15, 25, STOP_C)
      .build();
    // the rule names the station of the first stop and the second stop itself
    var joinRule = new FareLegJoinRule(
      NETWORK_RAIL.getId(),
      NETWORK_RAIL.getId(),
      STATION_B.getId(),
      STOP_B_BUS.stop.getId()
    );

    assertPricedAsOneLeg(service(joinRule), itinerary, TWO_ZONES);
  }

  @Test
  void joinedLegsOfDifferentNetworksOnlyMatchRulesWithoutNetwork() {
    var itinerary = newItinerary(STOP_A, 0)
      .bus(RAIL, 1, 0, 10, STOP_B1)
      .bus(BUS, 2, 15, 25, STOP_C)
      .build();
    var joinRule = new FareLegJoinRule(NETWORK_RAIL.getId(), NETWORK_BUS.getId(), null, null);

    assertPricedAsOneLeg(service(joinRule), itinerary, ANY_NETWORK);
  }

  @Test
  void chainOfJoinedLegs() {
    var itinerary = newItinerary(STOP_A, 0)
      .bus(RAIL, 1, 0, 10, STOP_B1)
      .bus(RAIL, 2, 15, 20, STOP_B2)
      .bus(RAIL, 3, 22, 30, STOP_C)
      .build();

    assertPricedAsOneLeg(service(RAIL_AT_SAME_STATION), itinerary, TWO_ZONES);
  }

  @Test
  void areaSetPredicatesSeeAllJoinedLegs() {
    var viaB = AreaSet.of(id("via-b"), List.of(ZONE_B));
    var viaBRule = rule("a-c-via-b", TWO_ZONES_VIA_B, ZONE_A, ZONE_C)
      .withNetworkId(NETWORK_RAIL.getId())
      .withPriority(1)
      .withAreaSetConditions(AreaSetConditions.of().withContains(viaB).build())
      .build();
    var otherRules = LEG_RULES.stream()
      .map(r ->
        FareLegRule.of(r.id(), r.fareProducts())
          .withLegGroupId(r.legGroupId())
          .withNetworkId(r.networkId())
          .withFromAreaId(r.fromAreaId())
          .withToAreaId(r.toAreaId())
          .withPriority(0)
          .build()
      )
      .toList();
    var service = GtfsFaresV2Service.of()
      .withLegRules(Stream.concat(otherRules.stream(), Stream.of(viaBRule)).toList())
      .withJoinRules(RAIL_AT_SAME_STATION)
      .withStopAreas(STOP_AREAS)
      .build();
    var itinerary = newItinerary(STOP_A, 0)
      .bus(RAIL, 1, 0, 10, STOP_B1)
      .bus(RAIL, 2, 15, 25, STOP_C)
      .build();

    assertPricedAsOneLeg(service, itinerary, TWO_ZONES_VIA_B);
  }

  private static void assertPricedAsOneLeg(
    GtfsFaresV2Service service,
    Itinerary itinerary,
    FareProduct product
  ) {
    var result = service.calculateFares(itinerary);
    var transitLegs = itinerary.listTransitLegs();
    var expected = FareOffer.of(transitLegs.getFirst().startTime(), product);
    transitLegs.forEach(leg -> assertThat(result.offersForLeg(leg)).containsExactly(expected));
  }

  private static GtfsFaresV2Service service(FareLegJoinRule... joinRules) {
    return GtfsFaresV2Service.of()
      .withLegRules(LEG_RULES)
      .withJoinRules(joinRules)
      .withStopAreas(STOP_AREAS)
      .build();
  }

  private static TransitLeg leg(Itinerary itinerary, int index) {
    return itinerary.listTransitLegs().get(index);
  }

  private static FareOffer offer(Itinerary itinerary, int index, FareProduct product) {
    return FareOffer.of(leg(itinerary, index).startTime(), product);
  }

  private static FareLegRuleBuilder rule(
    String id,
    FareProduct product,
    FeedScopedId from,
    FeedScopedId to
  ) {
    return FareLegRule.of(id(id), product)
      .withLegGroupId(id("group"))
      .withFromAreaId(from)
      .withToAreaId(to);
  }

  private static FareProduct product(String id, int euros) {
    return FareProduct.of(id(id), id, Money.euros(euros)).build();
  }

  private static Place place(String id, @Nullable Station station) {
    var builder = MODEL.stop(id);
    if (station != null) {
      builder.withParentStation(station);
    }
    return Place.forStop(builder.build());
  }
}
