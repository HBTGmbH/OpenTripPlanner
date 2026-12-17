package org.opentripplanner.ext.fares.model;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.utils.tostring.ToStringBuilder;

/**
 * A named set of areas, as defined in {@code area_sets.txt} of the
 * <a href="https://docs.google.com/document/d/1aF7huR6f_Dw-6Cxnu6QFBKfjEoDmPJcwOLk2nv2KVHM">
 * GTFS-Fares v2 area set predicates proposal</a>.
 *
 * @param areas       all areas of the set
 * @param anyOfGroups the areas split by {@code any_of_group}. Areas without a group form one group
 *                    of their own. A set without any {@code any_of_group} value has exactly one
 *                    group that holds all of its areas.
 */
public record AreaSet(
  FeedScopedId id,
  Set<FeedScopedId> areas,
  List<Set<FeedScopedId>> anyOfGroups
) implements Serializable {
  public AreaSet {
    Objects.requireNonNull(id);
    areas = Set.copyOf(areas);
    anyOfGroups = anyOfGroups.stream().map(Set::copyOf).toList();
    if (anyOfGroups.isEmpty()) {
      anyOfGroups = List.of(areas);
    }
  }

  /**
   * A set without {@code any_of_group}: all areas form one group.
   */
  public static AreaSet of(FeedScopedId id, Collection<FeedScopedId> areas) {
    return new AreaSet(id, Set.copyOf(areas), List.of());
  }

  /**
   * Does the set contain all the given areas?
   */
  public boolean containsAll(Collection<FeedScopedId> otherAreas) {
    return areas.containsAll(otherAreas);
  }

  /**
   * Does the set contain at least one of the given areas?
   */
  public boolean containsAnyOf(Collection<FeedScopedId> otherAreas) {
    return otherAreas.stream().anyMatch(areas::contains);
  }

  /**
   * How many of the given areas are in this set?
   */
  public long countMembers(Collection<FeedScopedId> otherAreas) {
    return otherAreas.stream().filter(areas::contains).count();
  }

  @Override
  public String toString() {
    return ToStringBuilder.of(AreaSet.class)
      .addObj("id", id)
      .addStr(
        "areas",
        areas.stream().map(FeedScopedId::toString).sorted().collect(Collectors.joining(","))
      )
      .toString();
  }
}
