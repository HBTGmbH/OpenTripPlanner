package org.opentripplanner.ext.fares.service.gtfs.v2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.opentripplanner.core.model.id.FeedScopedIdForTestFactory.id;
import static org.opentripplanner.model.plan.TestItineraryBuilder.newItinerary;

import com.google.common.collect.ImmutableMultimap;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.ext.fares.model.AreaSet;
import org.opentripplanner.ext.fares.model.AreaSetConditions;
import org.opentripplanner.ext.fares.model.FareLegRule;
import org.opentripplanner.ext.fares.model.FareLegRuleBuilder;
import org.opentripplanner.model.fare.FareOffer;
import org.opentripplanner.model.fare.FareProduct;
import org.opentripplanner.model.plan.Place;
import org.opentripplanner.model.plan.PlanTestConstants;
import org.opentripplanner.transit.model._data.TransitRepositoryForTest;
import org.opentripplanner.transit.model.basic.Money;

/**
 * The area set predicates of the GTFS-Fares v2 area set predicates proposal, and the
 * {@code any_of_group}, {@code max_area_count} and {@code is_bidirectional} extensions.
 */
class AreaSetsTest implements PlanTestConstants {

  private static final int ID = 100;

  private static final TransitRepositoryForTest MODEL = TransitRepositoryForTest.of();

  private static final FeedScopedId ZONE_A = id("zone-a");
  private static final FeedScopedId ZONE_B = id("zone-b");
  private static final FeedScopedId ZONE_C = id("zone-c");
  private static final FeedScopedId ZONE_D = id("zone-d");

  private static final Place STOP_A = place("a", 1);
  private static final Place STOP_B = place("b", 2);
  private static final Place STOP_C = place("c", 3);
  private static final Place STOP_D = place("d", 4);

  private static final ImmutableMultimap<FeedScopedId, FeedScopedId> STOP_AREAS =
    ImmutableMultimap.of(
      STOP_A.stop.getId(),
      ZONE_A,
      STOP_B.stop.getId(),
      ZONE_B,
      STOP_C.stop.getId(),
      ZONE_C,
      STOP_D.stop.getId(),
      ZONE_D
    );

  private static final FareProduct PRODUCT = FareProduct.of(
    id("single"),
    "Single ticket",
    Money.euros(3)
  ).build();

  private static final AreaSet B_AND_C = AreaSet.of(id("b-and-c"), List.of(ZONE_B, ZONE_C));
  private static final AreaSet ONLY_C = AreaSet.of(id("only-c"), List.of(ZONE_C));
  private static final AreaSet A_B_D = AreaSet.of(id("a-b-d"), List.of(ZONE_A, ZONE_B, ZONE_D));
  private static final AreaSet ALL_ZONES = AreaSet.of(
    id("all"),
    List.of(ZONE_A, ZONE_B, ZONE_C, ZONE_D)
  );
  private static final AreaSet B_THEN_C = new AreaSet(
    id("b-then-c"),
    Set.of(ZONE_B, ZONE_C),
    List.of(Set.of(ZONE_B), Set.of(ZONE_C))
  );

  private static Stream<Arguments> predicates() {
    return Stream.of(
      Arguments.of(
        "contains",
        AreaSetConditions.of().withContains(B_AND_C),
        List.of(STOP_B, STOP_C),
        true
      ),
      Arguments.of(
        "contains",
        AreaSetConditions.of().withContains(B_AND_C),
        List.of(STOP_B),
        false
      ),
      Arguments.of(
        "contains_any_of",
        AreaSetConditions.of().withContainsAnyOf(B_AND_C),
        List.of(STOP_C),
        true
      ),
      Arguments.of(
        "contains_any_of",
        AreaSetConditions.of().withContainsAnyOf(B_AND_C),
        List.of(),
        false
      ),
      Arguments.of(
        "any_of_group",
        AreaSetConditions.of().withContainsAnyOf(B_THEN_C),
        List.of(STOP_B, STOP_C),
        true
      ),
      Arguments.of(
        "any_of_group",
        AreaSetConditions.of().withContainsAnyOf(B_THEN_C),
        List.of(STOP_B),
        false
      ),
      Arguments.of(
        "contained_by",
        AreaSetConditions.of().withContainedBy(A_B_D),
        List.of(STOP_B),
        true
      ),
      Arguments.of(
        "contained_by",
        AreaSetConditions.of().withContainedBy(A_B_D),
        List.of(STOP_C),
        false
      ),
      Arguments.of("disjoint", AreaSetConditions.of().withDisjoint(ONLY_C), List.of(STOP_B), true),
      Arguments.of("disjoint", AreaSetConditions.of().withDisjoint(ONLY_C), List.of(STOP_C), false),
      Arguments.of(
        "contains_exactly",
        AreaSetConditions.of().withContainsExactly(A_B_D),
        List.of(STOP_B),
        true
      ),
      Arguments.of(
        "contains_exactly",
        AreaSetConditions.of().withContainsExactly(A_B_D),
        List.of(STOP_B, STOP_C),
        false
      ),
      Arguments.of(
        "max_area_count",
        AreaSetConditions.of().withMaxAreaCount(3, ALL_ZONES),
        List.of(STOP_B),
        true
      ),
      Arguments.of(
        "max_area_count",
        AreaSetConditions.of().withMaxAreaCount(3, ALL_ZONES),
        List.of(STOP_B, STOP_C),
        false
      )
    );
  }

  @ParameterizedTest(name = "{0} via {2} matches: {3}")
  @MethodSource("predicates")
  void predicate(
    String name,
    AreaSetConditions.Builder conditions,
    List<Place> intermediateStops,
    boolean matches
  ) {
    var rule = rule(false).withAreaSetConditions(conditions.build()).build();
    assertEquals(matches, matches(rule, STOP_A, intermediateStops, STOP_D));
  }

  private static Stream<Arguments> bidirectional() {
    return Stream.of(
      Arguments.of(true, STOP_A, STOP_D, true),
      Arguments.of(true, STOP_D, STOP_A, true),
      Arguments.of(false, STOP_A, STOP_D, true),
      Arguments.of(false, STOP_D, STOP_A, false)
    );
  }

  @ParameterizedTest(name = "bidirectional={0}, {1} to {2} matches: {3}")
  @MethodSource("bidirectional")
  void bidirectional(boolean bidirectional, Place from, Place to, boolean matches) {
    var rule = rule(bidirectional)
      .withAreaSetConditions(AreaSetConditions.of().withContains(B_AND_C).build())
      .build();
    assertEquals(matches, matches(rule, from, List.of(STOP_C, STOP_B), to));
  }

  private static FareLegRuleBuilder rule(boolean bidirectional) {
    return FareLegRule.of(id("rule"), PRODUCT)
      .withLegGroupId(id("group"))
      .withFromAreaId(ZONE_A)
      .withToAreaId(ZONE_D)
      .withBidirectional(bidirectional);
  }

  private static boolean matches(
    FareLegRule rule,
    Place from,
    List<Place> intermediateStops,
    Place to
  ) {
    var service = GtfsFaresV2Service.of().withLegRules(rule).withStopAreas(STOP_AREAS).build();
    var itinerary = newItinerary(from, 0).faresV2Rail(ID, 0, 50, intermediateStops, to).build();
    var leg = itinerary.legs().getFirst();
    var offers = service.calculateFares(itinerary).offersForLeg(leg);
    var expected = Set.of(FareOffer.of(leg.startTime(), PRODUCT));
    if (!offers.isEmpty()) {
      assertEquals(expected, offers);
    }
    return !offers.isEmpty();
  }

  private static Place place(String name, double coordinate) {
    return Place.forStop(MODEL.stop(name).withCoordinate(coordinate, coordinate).build());
  }
}
