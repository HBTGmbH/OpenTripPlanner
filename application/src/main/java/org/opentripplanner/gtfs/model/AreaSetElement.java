package org.opentripplanner.gtfs.model;

import org.onebusaway.csv_entities.schema.annotations.CsvField;
import org.onebusaway.csv_entities.schema.annotations.CsvFields;
import org.onebusaway.gtfs.model.IdentityBean;

/**
 * A row of {@code area_sets.txt} from the
 * <a href="https://docs.google.com/document/d/1aF7huR6f_Dw-6Cxnu6QFBKfjEoDmPJcwOLk2nv2KVHM">
 * GTFS-Fares v2 area set predicates proposal</a>: the area {@code areaId} is a member of the area
 * set {@code areaSetId}.
 * <p>
 * {@code any_of_group} is an extension of the proposal: the rows of a set that share a group form
 * one "at least one of" condition when the set is used as {@code contains_any_of_area_set_id}.
 * <p>
 * The file is not part of the GTFS specification, so OneBusAway does not know it and OTP registers
 * this class with the reader.
 */
@CsvFields(filename = "area_sets.txt", required = false)
public final class AreaSetElement extends IdentityBean<Integer> {

  @CsvField(ignore = true)
  private int id;

  @CsvField(name = "area_set_id")
  private String areaSetId;

  @CsvField(name = "area_id")
  private String areaId;

  @CsvField(name = "any_of_group", optional = true)
  private String anyOfGroup;

  @Override
  public Integer getId() {
    return id;
  }

  @Override
  public void setId(Integer id) {
    this.id = id;
  }

  public String getAreaSetId() {
    return areaSetId;
  }

  public void setAreaSetId(String areaSetId) {
    this.areaSetId = areaSetId;
  }

  public String getAreaId() {
    return areaId;
  }

  public void setAreaId(String areaId) {
    this.areaId = areaId;
  }

  public String getAnyOfGroup() {
    return anyOfGroup;
  }

  public void setAnyOfGroup(String anyOfGroup) {
    this.anyOfGroup = anyOfGroup;
  }
}
