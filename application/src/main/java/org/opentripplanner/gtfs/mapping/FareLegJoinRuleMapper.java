package org.opentripplanner.gtfs.mapping;

import java.util.Collection;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.opentripplanner.ext.fares.model.FareLegJoinRule;
import org.opentripplanner.graph_builder.issue.api.DataImportIssueStore;
import org.opentripplanner.gtfs.model.FareLegJoinRuleElement;

/**
 * Maps the rows of {@code fare_leg_join_rules.txt}.
 */
class FareLegJoinRuleMapper {

  private final IdFactory idFactory;
  private final DataImportIssueStore issueStore;

  FareLegJoinRuleMapper(IdFactory idFactory, DataImportIssueStore issueStore) {
    this.idFactory = idFactory;
    this.issueStore = issueStore;
  }

  Collection<FareLegJoinRule> map(Collection<FareLegJoinRuleElement> elements) {
    return elements.stream().map(this::map).filter(Objects::nonNull).toList();
  }

  @Nullable
  private FareLegJoinRule map(FareLegJoinRuleElement e) {
    var fromStopId = idFactory.createNullableId(blankToNull(e.getFromStopId()));
    var toStopId = idFactory.createNullableId(blankToNull(e.getToStopId()));
    if ((fromStopId == null) != (toStopId == null)) {
      issueStore.add(
        "InvalidFareLegJoinRule",
        "Fare leg join rule from network %s to network %s sets only one of from_stop_id and to_stop_id",
        e.getFromNetworkId(),
        e.getToNetworkId()
      );
      return null;
    }
    return new FareLegJoinRule(
      idFactory.createId(e.getFromNetworkId(), "fare leg join rule's from network"),
      idFactory.createId(e.getToNetworkId(), "fare leg join rule's to network"),
      fromStopId,
      toStopId
    );
  }

  @Nullable
  private static String blankToNull(@Nullable String value) {
    return value == null || value.isBlank() ? null : value;
  }
}
