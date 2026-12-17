package org.opentripplanner.transit.api.request;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.core.model.time.LocalDateRange;
import org.opentripplanner.core.model.time.TimePeriod;
import org.opentripplanner.model.TripTimeOnDate;
import org.opentripplanner.transit.api.model.FilterValues;
import org.opentripplanner.transit.model.basic.TransitMode;
import org.opentripplanner.transit.model.filter.selector.FilterRequest;
import org.opentripplanner.transit.model.filter.transit.TripTimeOnDateSelectRequest;
import org.opentripplanner.transit.model.site.StopLocation;
import org.opentripplanner.transit.service.ArrivalDeparture;
import org.opentripplanner.utils.lang.IntUtils;

public class TripTimeOnDateRequest {

  private final Set<StopLocation> stopLocations;

  @Nullable
  private final Instant time;

  private final List<LocalDateRange> serviceDateRanges;
  private final CancellationPolicy cancellationPolicy;
  private final FilterValues<TimePeriod> includeCallTimePeriods;
  private final FilterValues<FeedScopedId> includeAgencies;
  private final FilterValues<FeedScopedId> includeRoutes;
  private final FilterValues<FeedScopedId> excludeAgencies;
  private final FilterValues<FeedScopedId> excludeRoutes;
  private final FilterValues<TransitMode> includeModes;
  private final FilterValues<TransitMode> excludeModes;
  private final List<FilterRequest<TripTimeOnDateSelectRequest>> transitFilters;
  private final Duration timeWindow;
  private final ArrivalDeparture arrivalDeparture;
  private final int numberOfDepartures;
  private final Comparator<TripTimeOnDate> sortOrder;
  private final boolean includeMovedCalls;
  private final boolean respectTripEnds;
  private final boolean singleCallTime;
  private final boolean timeWindowEndExclusive;
  private final boolean stopCancellationsFromTripTimes;

  public TripTimeOnDateRequest(
    Collection<StopLocation> stopLocations,
    @Nullable Instant time,
    List<LocalDateRange> serviceDateRanges,
    Duration timeWindow,
    ArrivalDeparture arrivalDeparture,
    int numberOfDepartures,
    Comparator<TripTimeOnDate> sortOrder,
    CancellationPolicy cancellationPolicy,
    FilterValues<TimePeriod> includeCallTimePeriods,
    FilterValues<FeedScopedId> includeAgencies,
    FilterValues<FeedScopedId> includeRoutes,
    FilterValues<FeedScopedId> excludeAgencies,
    FilterValues<FeedScopedId> excludeRoutes,
    FilterValues<TransitMode> includeModes,
    FilterValues<TransitMode> excludeModes,
    List<FilterRequest<TripTimeOnDateSelectRequest>> transitFilters,
    boolean includeMovedCalls,
    boolean respectTripEnds,
    boolean singleCallTime,
    boolean timeWindowEndExclusive,
    boolean stopCancellationsFromTripTimes
  ) {
    this.stopLocations = Set.copyOf(stopLocations);
    this.serviceDateRanges = List.copyOf(serviceDateRanges);
    this.time = time;
    this.timeWindow = timeWindow;
    this.arrivalDeparture = arrivalDeparture;
    this.numberOfDepartures = IntUtils.requireNotNegative(numberOfDepartures, "numberOfDepartures");
    this.sortOrder = Objects.requireNonNull(sortOrder);
    this.cancellationPolicy = Objects.requireNonNull(cancellationPolicy);
    this.includeCallTimePeriods = includeCallTimePeriods;
    this.includeAgencies = includeAgencies;
    this.includeRoutes = includeRoutes;
    this.excludeAgencies = excludeAgencies;
    this.excludeRoutes = excludeRoutes;
    this.includeModes = includeModes;
    this.excludeModes = excludeModes;
    this.transitFilters = List.copyOf(transitFilters);
    this.includeMovedCalls = includeMovedCalls;
    this.respectTripEnds = respectTripEnds;
    this.singleCallTime = singleCallTime;
    this.timeWindowEndExclusive = timeWindowEndExclusive;
    this.stopCancellationsFromTripTimes = stopCancellationsFromTripTimes;

    boolean usesTimeWindow = time != null;
    boolean usesServiceDateRanges = !this.serviceDateRanges.isEmpty();
    if (usesTimeWindow == usesServiceDateRanges) {
      throw new IllegalArgumentException(
        "Either 'time' or 'serviceDateRanges' must be set as the time limitation, but not both."
      );
    }
  }

  public static TripTimeOnDateRequestBuilder of(Collection<StopLocation> stopLocations) {
    return new TripTimeOnDateRequestBuilder(stopLocations);
  }

  public Set<StopLocation> stopLocations() {
    return stopLocations;
  }

  /**
   * The start time for a time-window based search. Returns {@code null} when the search is limited
   * by {@link #serviceDateRanges()} instead.
   */
  @Nullable
  public Instant time() {
    return time;
  }

  /**
   * The service date ranges to limit the search by, using each trip time's service date. When this
   * is non-empty the search ignores {@link #time()} and {@link #timeWindow()}.
   */
  public List<LocalDateRange> serviceDateRanges() {
    return serviceDateRanges;
  }

  public CancellationPolicy cancellationPolicy() {
    return cancellationPolicy;
  }

  /**
   * Limit the returned output to the defined periods of time based on when the vehicle is scheduled
   * to visit the stop. At least one of the periods has to overlap with the visit at the stop, which
   * lasts from the scheduled arrival at the stop until the scheduled departure from it.
   */
  public FilterValues<TimePeriod> includeCallTimePeriods() {
    return includeCallTimePeriods;
  }

  public FilterValues<FeedScopedId> includeAgencies() {
    return includeAgencies;
  }

  public FilterValues<FeedScopedId> includeRoutes() {
    return includeRoutes;
  }

  public FilterValues<FeedScopedId> excludeAgencies() {
    return excludeAgencies;
  }

  public FilterValues<FeedScopedId> excludeRoutes() {
    return excludeRoutes;
  }

  public FilterValues<TransitMode> includeModes() {
    return includeModes;
  }

  public FilterValues<TransitMode> excludeModes() {
    return excludeModes;
  }

  public Duration timeWindow() {
    return timeWindow;
  }

  public ArrivalDeparture arrivalDeparture() {
    return arrivalDeparture;
  }

  public int numberOfDepartures() {
    return numberOfDepartures;
  }

  public Comparator<TripTimeOnDate> sortOrder() {
    return sortOrder;
  }

  public List<FilterRequest<TripTimeOnDateSelectRequest>> transitFilters() {
    return transitFilters;
  }

  /**
   * If true, a call that a real-time update moved to another stop, for example by a platform
   * change, is also returned at its scheduled stop. The call is taken from the trip's real-time
   * pattern, so its stop is the new stop and its scheduled stop is the requested one. This way a
   * departure board at the old platform can show the call as moved. If false, such a call is only
   * returned at its new stop.
   */
  public boolean includeMovedCalls() {
    return includeMovedCalls;
  }

  /**
   * If true, the last call of a trip is never a departure and the first call is never an arrival,
   * whatever the pick-up and drop-off types in the data say. Feeds often allow boarding at the last
   * stop, which would otherwise put terminating trips on a departure board.
   */
  public boolean respectTripEnds() {
    return respectTripEnds;
  }

  /**
   * If true, each call has a single time: its departure, or its arrival if only alighting is
   * possible at the call or only {@link ArrivalDeparture#ARRIVALS} are requested. The real-time
   * time is used, falling back to the scheduled time. The time window is applied to this time, and
   * the calls are sorted by it; {@link #sortOrder()} is then not used.
   * <p>
   * If false, a call is in the time window if its arrival or its departure is, depending on
   * {@link #arrivalDeparture()}, and the calls are sorted by {@link #sortOrder()}.
   */
  public boolean singleCallTime() {
    return singleCallTime;
  }

  /**
   * If true, the time window is {@code [time, time + timeWindow)}, so a call at the end of the
   * window is not included. If false, the end is included. Back-to-back windows then return the
   * calls at the boundary twice.
   */
  public boolean timeWindowEndExclusive() {
    return timeWindowEndExclusive;
  }

  /**
   * If true, a call whose stop is canceled in the real-time trip times (a skipped stop without a
   * new stop pattern) counts as canceled for the {@link #cancellationPolicy()}, as the policy
   * describes. If false, only a stop canceled in the stop pattern counts, so such a call is
   * returned even when cancellations are not included.
   */
  public boolean stopCancellationsFromTripTimes() {
    return stopCancellationsFromTripTimes;
  }
}
