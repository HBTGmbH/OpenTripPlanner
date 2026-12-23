package org.opentripplanner.ext.fares.model;

import java.io.Serializable;
import org.jspecify.annotations.Nullable;

/**
 * The area set predicates of a fare leg rule, from the
 * <a href="https://docs.google.com/document/d/1aF7huR6f_Dw-6Cxnu6QFBKfjEoDmPJcwOLk2nv2KVHM">
 * GTFS-Fares v2 area set predicates proposal</a>. They are evaluated on all the areas of all the
 * stops that a leg visits: the boarding stop, the intermediate stops and the alighting stop.
 *
 * @param contains          the leg visits every area of the set
 * @param containsAnyOf     the leg visits at least one area of each {@code any_of_group} of the set
 * @param containedBy       every stop of the leg is in at least one area of the set
 * @param disjoint          the leg visits none of the areas of the set
 * @param containsExactly   the areas the leg visits are exactly the areas of the set
 * @param maxAreaCount      extension: the leg visits at most this many areas of
 *                          {@code areaCountAreaSet}
 * @param areaCountAreaSet  extension: the areas that {@code maxAreaCount} counts. Required if
 *                          {@code maxAreaCount} is set.
 */
public record AreaSetConditions(
  @Nullable AreaSet contains,
  @Nullable AreaSet containsAnyOf,
  @Nullable AreaSet containedBy,
  @Nullable AreaSet disjoint,
  @Nullable AreaSet containsExactly,
  @Nullable Integer maxAreaCount,
  @Nullable AreaSet areaCountAreaSet
) implements Serializable {
  public static final AreaSetConditions NONE = new AreaSetConditions(
    null,
    null,
    null,
    null,
    null,
    null,
    null
  );

  public AreaSetConditions {
    if (maxAreaCount != null && areaCountAreaSet == null) {
      throw new IllegalArgumentException("max_area_count requires area_count_area_set_id");
    }
  }

  public static Builder of() {
    return new Builder();
  }

  public boolean isEmpty() {
    return this.equals(NONE);
  }

  public static final class Builder {

    private AreaSet contains;
    private AreaSet containsAnyOf;
    private AreaSet containedBy;
    private AreaSet disjoint;
    private AreaSet containsExactly;
    private Integer maxAreaCount;
    private AreaSet areaCountAreaSet;

    private Builder() {}

    public Builder withContains(@Nullable AreaSet contains) {
      this.contains = contains;
      return this;
    }

    public Builder withContainsAnyOf(@Nullable AreaSet containsAnyOf) {
      this.containsAnyOf = containsAnyOf;
      return this;
    }

    public Builder withContainedBy(@Nullable AreaSet containedBy) {
      this.containedBy = containedBy;
      return this;
    }

    public Builder withDisjoint(@Nullable AreaSet disjoint) {
      this.disjoint = disjoint;
      return this;
    }

    public Builder withContainsExactly(@Nullable AreaSet containsExactly) {
      this.containsExactly = containsExactly;
      return this;
    }

    public Builder withMaxAreaCount(
      @Nullable Integer maxAreaCount,
      @Nullable AreaSet countedAreas
    ) {
      this.maxAreaCount = maxAreaCount;
      this.areaCountAreaSet = countedAreas;
      return this;
    }

    public AreaSetConditions build() {
      var conditions = new AreaSetConditions(
        contains,
        containsAnyOf,
        containedBy,
        disjoint,
        containsExactly,
        maxAreaCount,
        areaCountAreaSet
      );
      return conditions.isEmpty() ? NONE : conditions;
    }
  }
}
