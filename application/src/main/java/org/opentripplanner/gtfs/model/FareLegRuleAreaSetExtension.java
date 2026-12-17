package org.opentripplanner.gtfs.model;

import org.onebusaway.csv_entities.schema.annotations.CsvField;
import org.onebusaway.csv_entities.schema.annotations.CsvFields;

/**
 * The columns of {@code fare_leg_rules.txt} from the
 * <a href="https://docs.google.com/document/d/1aF7huR6f_Dw-6Cxnu6QFBKfjEoDmPJcwOLk2nv2KVHM">
 * GTFS-Fares v2 area set predicates proposal</a>, read as a OneBusAway extension of
 * {@link org.onebusaway.gtfs.model.FareLegRule}.
 * <p>
 * {@code max_area_count}, {@code area_count_area_set_id} and {@code is_bidirectional} are further
 * extensions of the proposal.
 */
@CsvFields(filename = "fare_leg_rules.txt", required = false)
public final class FareLegRuleAreaSetExtension {

  @CsvField(name = "contains_area_set_id", optional = true)
  private String containsAreaSetId;

  @CsvField(name = "contains_any_of_area_set_id", optional = true)
  private String containsAnyOfAreaSetId;

  @CsvField(name = "contained_by_area_set_id", optional = true)
  private String containedByAreaSetId;

  @CsvField(name = "disjoint_area_set_id", optional = true)
  private String disjointAreaSetId;

  @CsvField(name = "contains_exactly_area_set_id", optional = true)
  private String containsExactlyAreaSetId;

  @CsvField(name = "max_area_count", optional = true)
  private Integer maxAreaCount;

  @CsvField(name = "area_count_area_set_id", optional = true)
  private String areaCountAreaSetId;

  @CsvField(name = "is_bidirectional", optional = true)
  private Integer isBidirectional;

  public String getContainsAreaSetId() {
    return containsAreaSetId;
  }

  public void setContainsAreaSetId(String containsAreaSetId) {
    this.containsAreaSetId = containsAreaSetId;
  }

  public String getContainsAnyOfAreaSetId() {
    return containsAnyOfAreaSetId;
  }

  public void setContainsAnyOfAreaSetId(String containsAnyOfAreaSetId) {
    this.containsAnyOfAreaSetId = containsAnyOfAreaSetId;
  }

  public String getContainedByAreaSetId() {
    return containedByAreaSetId;
  }

  public void setContainedByAreaSetId(String containedByAreaSetId) {
    this.containedByAreaSetId = containedByAreaSetId;
  }

  public String getDisjointAreaSetId() {
    return disjointAreaSetId;
  }

  public void setDisjointAreaSetId(String disjointAreaSetId) {
    this.disjointAreaSetId = disjointAreaSetId;
  }

  public String getContainsExactlyAreaSetId() {
    return containsExactlyAreaSetId;
  }

  public void setContainsExactlyAreaSetId(String containsExactlyAreaSetId) {
    this.containsExactlyAreaSetId = containsExactlyAreaSetId;
  }

  public Integer getMaxAreaCount() {
    return maxAreaCount;
  }

  public void setMaxAreaCount(Integer maxAreaCount) {
    this.maxAreaCount = maxAreaCount;
  }

  public String getAreaCountAreaSetId() {
    return areaCountAreaSetId;
  }

  public void setAreaCountAreaSetId(String areaCountAreaSetId) {
    this.areaCountAreaSetId = areaCountAreaSetId;
  }

  public Integer getIsBidirectional() {
    return isBidirectional;
  }

  public void setIsBidirectional(Integer isBidirectional) {
    this.isBidirectional = isBidirectional;
  }
}
