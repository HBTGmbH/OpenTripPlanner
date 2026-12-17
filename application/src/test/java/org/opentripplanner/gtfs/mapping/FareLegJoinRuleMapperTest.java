package org.opentripplanner.gtfs.mapping;

import static com.google.common.truth.Truth.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.ext.fares.model.FareLegJoinRule;
import org.opentripplanner.graph_builder.issue.api.DataImportIssue;
import org.opentripplanner.graph_builder.issue.service.DefaultDataImportIssueStore;
import org.opentripplanner.gtfs.model.FareLegJoinRuleElement;

class FareLegJoinRuleMapperTest {

  private static final IdFactory ID_FACTORY = new IdFactory("A");

  @Test
  void map() {
    var mapper = new FareLegJoinRuleMapper(ID_FACTORY, new DefaultDataImportIssueStore());

    var rules = mapper.map(
      List.of(element("rail", "bus", "station", "stop"), element("rail", "rail", "", null))
    );

    assertThat(rules).containsExactly(
      new FareLegJoinRule(id("rail"), id("bus"), id("station"), id("stop")),
      new FareLegJoinRule(id("rail"), id("rail"), null, null)
    );
  }

  @Test
  void onlyOneStopId() {
    var issues = new DefaultDataImportIssueStore();
    var mapper = new FareLegJoinRuleMapper(ID_FACTORY, issues);

    assertThat(mapper.map(List.of(element("rail", "bus", "station", null)))).isEmpty();
    assertThat(issues.listIssues().stream().map(DataImportIssue::getType)).containsExactly(
      "InvalidFareLegJoinRule"
    );
  }

  private static FareLegJoinRuleElement element(
    String fromNetwork,
    String toNetwork,
    String fromStop,
    String toStop
  ) {
    var e = new FareLegJoinRuleElement();
    e.setFromNetworkId(fromNetwork);
    e.setToNetworkId(toNetwork);
    e.setFromStopId(fromStop);
    e.setToStopId(toStop);
    return e;
  }

  private static FeedScopedId id(String id) {
    return new FeedScopedId("A", id);
  }
}
