package org.opentripplanner.gtfs.graphbuilder;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.onebusaway.gtfs.services.GtfsRelationalDao;
import org.opentripplanner.framework.application.OTPFeature;
import org.opentripplanner.gtfs.model.AreaSetElement;
import org.opentripplanner.gtfs.model.FareLegJoinRuleElement;
import org.opentripplanner.gtfs.model.FareLegRuleAreaSetExtension;

/**
 * Reads the files and columns that OneBusAway does not know: {@code area_sets.txt}, the area set
 * columns of {@code fare_leg_rules.txt} and {@code fare_leg_join_rules.txt}.
 */
class GtfsBundleFaresV2ExtensionsTest {

  private static final Map<String, String> FEED = Map.ofEntries(
    Map.entry(
      "agency.txt",
      """
      agency_id,agency_name,agency_url,agency_timezone
      agency,Agency,https://example.com,Europe/Berlin
      """
    ),
    Map.entry(
      "routes.txt",
      """
      route_id,agency_id,route_short_name,route_type
      route,agency,R1,2
      """
    ),
    Map.entry(
      "stops.txt",
      """
      stop_id,stop_name,stop_lat,stop_lon
      a,A,54.0,10.0
      c,C,54.1,10.1
      """
    ),
    Map.entry(
      "calendar.txt",
      """
      service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date
      service,1,1,1,1,1,1,1,20260101,20261231
      """
    ),
    Map.entry(
      "trips.txt",
      """
      route_id,service_id,trip_id
      route,service,trip
      """
    ),
    Map.entry(
      "stop_times.txt",
      """
      trip_id,arrival_time,departure_time,stop_id,stop_sequence
      trip,08:00:00,08:00:00,a,1
      trip,08:30:00,08:30:00,c,2
      """
    ),
    Map.entry(
      "areas.txt",
      """
      area_id,area_name
      zone-a,A
      zone-b,B
      zone-c,C
      """
    ),
    Map.entry(
      "area_sets.txt",
      """
      area_set_id,area_id,any_of_group
      via-b,zone-b,
      all,zone-b,g1
      all,zone-c,g2
      """
    ),
    Map.entry(
      "fare_products.txt",
      """
      fare_product_id,amount,currency
      single,3.00,EUR
      """
    ),
    Map.entry(
      "fare_leg_rules.txt",
      """
      leg_group_id,from_area_id,to_area_id,fare_product_id,contains_area_set_id,max_area_count,area_count_area_set_id,is_bidirectional
      group,zone-a,zone-c,single,via-b,2,all,1
      group,zone-c,zone-a,single,,,,
      """
    ),
    Map.entry(
      "fare_leg_join_rules.txt",
      """
      from_network_id,to_network_id,from_stop_id,to_stop_id
      rail,rail,,
      rail,bus,a,c
      """
    )
  );

  @Test
  void readAreaSets(@TempDir Path dir) throws IOException {
    for (var file : FEED.entrySet()) {
      Files.writeString(dir.resolve(file.getKey()), file.getValue());
    }

    var dao = load(dir);

    var elements = dao
      .getAllEntitiesForType(AreaSetElement.class)
      .stream()
      .sorted(
        Comparator.comparing(AreaSetElement::getAreaSetId).thenComparing(AreaSetElement::getAreaId)
      )
      .map(e -> e.getAreaSetId() + ":" + e.getAreaId() + ":" + e.getAnyOfGroup())
      .toList();
    assertThat(elements).containsExactly("all:zone-b:g1", "all:zone-c:g2", "via-b:zone-b:null");

    var rules = dao
      .getAllFareLegRules()
      .stream()
      .sorted(Comparator.comparing(r -> r.getFromArea().getAreaId()))
      .toList();
    var extension = rules.getFirst().getExtension(FareLegRuleAreaSetExtension.class);
    assertEquals("via-b", extension.getContainsAreaSetId());
    assertEquals(2, extension.getMaxAreaCount());
    assertEquals("all", extension.getAreaCountAreaSetId());
    assertEquals(1, extension.getIsBidirectional());

    var empty = rules.getLast().getExtension(FareLegRuleAreaSetExtension.class);
    assertNull(empty.getContainsAreaSetId());
    assertNull(empty.getIsBidirectional());
  }

  @Test
  void readFareLegJoinRules(@TempDir Path dir) throws IOException {
    for (var file : FEED.entrySet()) {
      Files.writeString(dir.resolve(file.getKey()), file.getValue());
    }

    var rules = load(dir)
      .getAllEntitiesForType(FareLegJoinRuleElement.class)
      .stream()
      .map(r ->
        String.join(
          ":",
          r.getFromNetworkId(),
          r.getToNetworkId(),
          r.getFromStopId(),
          r.getToStopId()
        )
      )
      .sorted()
      .toList();
    assertThat(rules).containsExactly("rail:bus:a:c", "rail:rail:null:null");
  }

  private static GtfsRelationalDao load(Path dir) {
    var dao = new GtfsRelationalDao[1];
    OTPFeature.FaresV2.testOn(() -> {
      try {
        dao[0] = GtfsBundleTestFactory.forTest(dir.toFile(), "F").loadDao();
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    });
    return dao[0];
  }
}
