package org.opentripplanner.gtfs.model;

import org.onebusaway.csv_entities.schema.annotations.CsvField;
import org.onebusaway.csv_entities.schema.annotations.CsvFields;
import org.onebusaway.gtfs.model.IdentityBean;

/**
 * A row of {@code fare_leg_join_rules.txt}. OneBusAway does not know the file, so OTP registers
 * this class with the reader.
 */
@CsvFields(filename = "fare_leg_join_rules.txt", required = false)
public final class FareLegJoinRuleElement extends IdentityBean<Integer> {

  @CsvField(ignore = true)
  private int id;

  @CsvField(name = "from_network_id")
  private String fromNetworkId;

  @CsvField(name = "to_network_id")
  private String toNetworkId;

  @CsvField(name = "from_stop_id", optional = true)
  private String fromStopId;

  @CsvField(name = "to_stop_id", optional = true)
  private String toStopId;

  @Override
  public Integer getId() {
    return id;
  }

  @Override
  public void setId(Integer id) {
    this.id = id;
  }

  public String getFromNetworkId() {
    return fromNetworkId;
  }

  public void setFromNetworkId(String fromNetworkId) {
    this.fromNetworkId = fromNetworkId;
  }

  public String getToNetworkId() {
    return toNetworkId;
  }

  public void setToNetworkId(String toNetworkId) {
    this.toNetworkId = toNetworkId;
  }

  public String getFromStopId() {
    return fromStopId;
  }

  public void setFromStopId(String fromStopId) {
    this.fromStopId = fromStopId;
  }

  public String getToStopId() {
    return toStopId;
  }

  public void setToStopId(String toStopId) {
    this.toStopId = toStopId;
  }
}
