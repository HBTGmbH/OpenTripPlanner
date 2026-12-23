package org.opentripplanner.ext.fares.model;

import java.io.Serializable;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.opentripplanner.core.model.id.FeedScopedId;

/**
 * A row of {@code fare_leg_join_rules.txt}: a transfer from a leg of {@code fromNetworkId} to a leg
 * of {@code toNetworkId} joins both legs into one effective fare leg.
 *
 * @param fromStopId the stop or station where the first leg ends. If null, the first leg must end
 *                   at the station (or stop) where the second leg starts.
 * @param toStopId   the stop or station where the second leg starts. Set if and only if
 *                   {@code fromStopId} is set.
 */
public record FareLegJoinRule(
  FeedScopedId fromNetworkId,
  FeedScopedId toNetworkId,
  @Nullable FeedScopedId fromStopId,
  @Nullable FeedScopedId toStopId
) implements Serializable {
  public FareLegJoinRule {
    Objects.requireNonNull(fromNetworkId);
    Objects.requireNonNull(toNetworkId);
    if ((fromStopId == null) != (toStopId == null)) {
      throw new IllegalArgumentException("from_stop_id and to_stop_id must be set together");
    }
  }

  public String feedId() {
    return fromNetworkId.getFeedId();
  }
}
