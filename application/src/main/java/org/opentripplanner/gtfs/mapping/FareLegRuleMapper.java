package org.opentripplanner.gtfs.mapping;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.onebusaway.gtfs.model.AgencyAndId;
import org.onebusaway.gtfs.model.Area;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.ext.fares.model.AreaSet;
import org.opentripplanner.ext.fares.model.AreaSetConditions;
import org.opentripplanner.ext.fares.model.FareDistance;
import org.opentripplanner.ext.fares.model.FareLegRule;
import org.opentripplanner.ext.fares.model.Timeframe;
import org.opentripplanner.graph_builder.issue.api.DataImportIssueStore;
import org.opentripplanner.gtfs.model.FareLegRuleAreaSetExtension;

class FareLegRuleMapper {

  private final IdFactory idFactory;
  private final FareProductMapper fareProductMapper;
  private final TimeframeMapper timeframeMapper;
  private final AreaSetMapper areaSetMapper;
  private final DataImportIssueStore issueStore;

  public FareLegRuleMapper(
    IdFactory idFactory,
    FareProductMapper fareProductMapper,
    TimeframeMapper timeframeMapper,
    AreaSetMapper areaSetMapper,
    DataImportIssueStore issueStore
  ) {
    this.idFactory = idFactory;
    this.fareProductMapper = fareProductMapper;
    this.timeframeMapper = timeframeMapper;
    this.areaSetMapper = areaSetMapper;
    this.issueStore = issueStore;
  }

  public Collection<FareLegRule> map(
    Collection<org.onebusaway.gtfs.model.FareLegRule> allFareLegRules
  ) {
    return allFareLegRules.stream().map(this::map).filter(Objects::nonNull).toList();
  }

  @Nullable
  private FareLegRule map(org.onebusaway.gtfs.model.FareLegRule r) {
    var fareProductId = idFactory.createId(r.getFareProductId(), "fare leg rule's fare product id");
    var productsForRule = fareProductMapper.findFareProducts(fareProductId);
    if (productsForRule.isEmpty()) {
      issueStore.add(
        "UnknownFareProductId",
        "Fare leg rule %s refers to unknown fare product %s",
        r.getId(),
        fareProductId
      );
      return null;
    }

    var extension = r.getExtension(FareLegRuleAreaSetExtension.class);
    var unknownAreaSet = findUnknownAreaSetId(extension);
    if (unknownAreaSet != null) {
      // ignoring the predicate would make the rule match more legs than intended
      issueStore.add(
        "UnknownAreaSetId",
        "Fare leg rule %s refers to unknown area set %s",
        r.getId(),
        unknownAreaSet
      );
      return null;
    }
    if (
      extension != null &&
      extension.getMaxAreaCount() != null &&
      isBlank(extension.getAreaCountAreaSetId())
    ) {
      issueStore.add(
        "MaxAreaCountWithoutAreaSet",
        "Fare leg rule %s has a max_area_count but no area_count_area_set_id",
        r.getId()
      );
      return null;
    }

    var ruleId = idFactory.createId(r.getId(), "fare leg rule");
    var builder = FareLegRule.of(ruleId, productsForRule)
      .withLegGroupId(idFactory.createNullableId(r.getLegGroupId()))
      .withNetworkId(idFactory.createNullableId(r.getNetworkId()))
      .withFromAreaId(areaId(r.getFromArea()))
      .withToAreaId(areaId(r.getToArea()))
      .withFareDistance(createFareDistance(r))
      .withFromTimeframes(mapTimeframe(r.getFromTimeframeGroupId()))
      .withToTimeframes(mapTimeframe(r.getToTimeframeGroupId()))
      .withAreaSetConditions(mapAreaSetConditions(extension))
      .withBidirectional(
        extension != null && Integer.valueOf(1).equals(extension.getIsBidirectional())
      );
    r.getRulePriorityOption().ifPresent(builder::withPriority);
    return builder.build();
  }

  private AreaSetConditions mapAreaSetConditions(@Nullable FareLegRuleAreaSetExtension e) {
    if (e == null) {
      return AreaSetConditions.NONE;
    }
    return AreaSetConditions.of()
      .withContains(areaSet(e.getContainsAreaSetId()))
      .withContainsAnyOf(areaSet(e.getContainsAnyOfAreaSetId()))
      .withContainedBy(areaSet(e.getContainedByAreaSetId()))
      .withDisjoint(areaSet(e.getDisjointAreaSetId()))
      .withContainsExactly(areaSet(e.getContainsExactlyAreaSetId()))
      .withMaxAreaCount(e.getMaxAreaCount(), areaSet(e.getAreaCountAreaSetId()))
      .build();
  }

  /**
   * The first area set id of the rule that {@code area_sets.txt} does not define, or null.
   */
  @Nullable
  private FeedScopedId findUnknownAreaSetId(@Nullable FareLegRuleAreaSetExtension e) {
    if (e == null) {
      return null;
    }
    return Stream.of(
      e.getContainsAreaSetId(),
      e.getContainsAnyOfAreaSetId(),
      e.getContainedByAreaSetId(),
      e.getDisjointAreaSetId(),
      e.getContainsExactlyAreaSetId(),
      e.getAreaCountAreaSetId()
    )
      .filter(id -> !isBlank(id))
      .map(this::areaSetId)
      .filter(id -> areaSetMapper.findAreaSet(id).isEmpty())
      .findFirst()
      .orElse(null);
  }

  @Nullable
  private AreaSet areaSet(@Nullable String id) {
    return isBlank(id) ? null : areaSetMapper.findAreaSet(areaSetId(id)).orElseThrow();
  }

  private FeedScopedId areaSetId(String id) {
    return idFactory.createId(id, "fare leg rule's area set");
  }

  private static boolean isBlank(@Nullable String value) {
    return value == null || value.isBlank();
  }

  private FeedScopedId areaId(@Nullable Area area) {
    if (area == null) {
      return null;
    } else {
      return idFactory.createId(area.getAreaId(), "area");
    }
  }

  private static FareDistance createFareDistance(
    org.onebusaway.gtfs.model.FareLegRule fareLegRule
  ) {
    final Integer distanceType = fareLegRule.getDistanceType();
    if (distanceType == null) {
      return null;
    }
    return switch (distanceType) {
      case 0 -> new FareDistance.Stops(
        optionalInt(fareLegRule.getMinDistance()).orElse(0),
        optionalInt(fareLegRule.getMaxDistance()).orElse(Integer.MAX_VALUE)
      );
      case 1 -> throw new IllegalArgumentException("Distance type 1 is not supported");
      default -> null;
    };
  }

  private Collection<Timeframe> mapTimeframe(@Nullable AgencyAndId id) {
    if (id == null) {
      return List.of();
    }
    var groupId = idFactory.createId(id, "fare leg rule's timeframe group id");
    return timeframeMapper.findTimeframes(groupId);
  }

  private static OptionalInt optionalInt(Double value) {
    if (value == null) {
      return OptionalInt.empty();
    } else {
      return OptionalInt.of(value.intValue());
    }
  }
}
