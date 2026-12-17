package org.opentripplanner.transit.service;

import static org.opentripplanner.transit.service.ArrivalDeparture.ARRIVALS;
import static org.opentripplanner.transit.service.ArrivalDeparture.DEPARTURES;
import static org.opentripplanner.utils.time.ServiceDateUtils.calculateRunningDates;

import com.google.common.collect.MinMaxPriorityQueue;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.opentripplanner.model.PickDrop;
import org.opentripplanner.model.StopTimesInPattern;
import org.opentripplanner.model.TripTimeOnDate;
import org.opentripplanner.transit.api.request.TripTimeOnDateRequest;
import org.opentripplanner.transit.model.filter.expr.Matcher;
import org.opentripplanner.transit.model.filter.transit.TripTimeOnDateMatcherFactory;
import org.opentripplanner.transit.model.network.TripPattern;
import org.opentripplanner.transit.model.site.StopLocation;
import org.opentripplanner.transit.model.timetable.Timetable;
import org.opentripplanner.transit.model.timetable.Trip;
import org.opentripplanner.transit.model.timetable.TripTimes;
import org.opentripplanner.utils.time.ServiceDateUtils;

public class StopTimesHelper {

  private final TransitService transitService;

  StopTimesHelper(TransitService transitService) {
    this.transitService = transitService;
  }

  /**
   * Fetch upcoming vehicle departures from a stop. It goes through all patterns passing the stop
   * for the given time-window `[startTime, startTime+timeRange]`. It uses a priority queue to keep
   * track of the next departures. The queue is shared between all dates, as services from earlier
   * service dates can visit the stop later than the current service date's services. This happens
   * with sleeper trains and multi-day services.
   * <p>
   * TODO: Add frequency based trips
   *
   * @param stop                         Stop object to perform the search for
   * @param startTime                    Start time for the search.
   * @param timeRange                    Searches forward for timeRange from startTime
   * @param numberOfDeparturesPerPattern Number of departures to fetch per pattern
   * @param arrivalDeparture             Filter by arrivals, departures, or both
   * @param includeCancelledTrips        If true, cancelled trips will also be included in result
   * @param tripTimeOnDateMatcher        An optional matcher to filter out trip times
   */
  List<StopTimesInPattern> stopTimesForStop(
    StopLocation stop,
    Instant startTime,
    Duration timeRange,
    int numberOfDeparturesPerPattern,
    ArrivalDeparture arrivalDeparture,
    boolean includeCancelledTrips,
    Comparator<TripTimeOnDate> sortOrder,
    @Nullable Matcher<TripTimeOnDate> tripTimeOnDateMatcher
  ) {
    return stopTimesForStop(
      stop,
      startTime,
      timeRange,
      numberOfDeparturesPerPattern,
      arrivalDeparture,
      includeCancelledTrips,
      sortOrder,
      tripTimeOnDateMatcher,
      SearchOptions.NONE
    );
  }

  private List<StopTimesInPattern> stopTimesForStop(
    StopLocation stop,
    Instant startTime,
    Duration timeRange,
    int numberOfDeparturesPerPattern,
    ArrivalDeparture arrivalDeparture,
    boolean includeCancelledTrips,
    Comparator<TripTimeOnDate> sortOrder,
    @Nullable Matcher<TripTimeOnDate> tripTimeOnDateMatcher,
    SearchOptions options
  ) {
    if (numberOfDeparturesPerPattern <= 0) {
      return List.of();
    }

    List<StopTimesInPattern> result = new ArrayList<>();

    // Fetch all patterns, including those from realtime sources
    Collection<TripPattern> patterns = transitService.findPatterns(stop, true);

    for (TripPattern pattern : patterns) {
      Queue<TripTimeOnDate> pq = listTripTimeOnDatesForPatternAtStop(
        stop,
        pattern,
        startTime,
        timeRange,
        numberOfDeparturesPerPattern,
        arrivalDeparture,
        includeCancelledTrips,
        sortOrder,
        tripTimeOnDateMatcher,
        options
      );

      result.addAll(getStopTimesInPattern(pattern, pq));
    }

    return result;
  }

  List<TripTimeOnDate> findTripTimesOnDate(TripTimeOnDateRequest request) {
    Matcher<TripTimeOnDate> matcher = TripTimeOnDateMatcherFactory.of(request);
    var options = SearchOptions.of(request);
    var sortOrder = request.singleCallTime()
      ? callTimeOrder(request.arrivalDeparture(), options)
      : request.sortOrder();
    Stream<TripTimeOnDate> tripTimes = request.serviceDateRanges().isEmpty()
      ? findTripTimesInTimeWindow(request, matcher, sortOrder, options)
      : findTripTimesInServiceDateRanges(request, matcher);
    return tripTimes.sorted(sortOrder).limit(request.numberOfDepartures()).toList();
  }

  private Stream<TripTimeOnDate> findTripTimesInTimeWindow(
    TripTimeOnDateRequest request,
    Matcher<TripTimeOnDate> matcher,
    Comparator<TripTimeOnDate> sortOrder,
    SearchOptions options
  ) {
    return request
      .stopLocations()
      .stream()
      .flatMap(stopLocation ->
        stopTimesForStop(
          stopLocation,
          request.time(),
          request.timeWindow(),
          request.numberOfDepartures(),
          request.arrivalDeparture(),
          request.cancellationPolicy().includesCancellations(),
          sortOrder,
          matcher,
          options
        )
          .stream()
          .flatMap(st -> st.times.stream())
      );
  }

  /**
   * Find trip times limited by service date instead of a time window. All trip times at the
   * requested stops whose service date falls within any of the requested ranges are returned,
   * filtered by the given matcher.
   */
  private Stream<TripTimeOnDate> findTripTimesInServiceDateRanges(
    TripTimeOnDateRequest request,
    Matcher<TripTimeOnDate> matcher
  ) {
    boolean includeCancellations = request.cancellationPolicy().includesCancellations();
    ZoneId zone = transitService.getTimeZone();
    LocalDate defaultStart = ServiceDateUtils.asServiceDay(
      ServiceDateUtils.asStartOfService(transitService.getTransitServiceStarts(), zone)
    );
    LocalDate defaultEndExclusive = ServiceDateUtils.asServiceDay(
      ServiceDateUtils.asStartOfService(transitService.getTransitServiceEnds(), zone)
    ).plusDays(1);
    return request
      .serviceDateRanges()
      .stream()
      .flatMap(range -> range.asLocalDates(defaultStart, defaultEndExclusive).stream())
      .distinct()
      .flatMap(serviceDate ->
        request
          .stopLocations()
          .stream()
          .flatMap(stop ->
            stopTimesForStop(stop, serviceDate, request.arrivalDeparture(), includeCancellations)
              .stream()
              .flatMap(st -> st.times.stream())
          )
      )
      .filter(matcher::match);
  }

  /**
   * Get a list of all trips that pass through a stop during a single ServiceDate. Useful when
   * creating complete stop timetables for a single day.
   *
   * @param stop        Stop object to perform the search for
   * @param serviceDate Return all departures for the specified date
   */
  List<StopTimesInPattern> stopTimesForStop(
    StopLocation stop,
    LocalDate serviceDate,
    ArrivalDeparture arrivalDeparture,
    boolean includeCancellations
  ) {
    List<StopTimesInPattern> ret = new ArrayList<>();

    var servicesRunning = transitService.getServiceCodesRunningForDate(serviceDate);
    Instant midnight = ServiceDateUtils.asStartOfService(
      serviceDate,
      transitService.getTimeZone()
    ).toInstant();

    for (TripPattern pattern : transitService.findPatterns(stop, true)) {
      StopTimesInPattern stopTimes = new StopTimesInPattern(pattern);
      Timetable tt = transitService.findTimetable(pattern, serviceDate);
      List<StopLocation> stops = pattern.getStops();
      for (int i = 0; i < stops.size(); i++) {
        StopLocation currStop = stops.get(i);
        if (currStop == stop) {
          if (skipByPickUpDropOff(pattern, arrivalDeparture, i, SearchOptions.NONE)) {
            continue;
          }
          if (skipByStopCancellation(pattern, includeCancellations, i)) {
            continue;
          }
          for (TripTimes<?> t : tt.getTripTimes()) {
            if (TripTimesHelper.skipByTripCancellationOrDeletion(t, includeCancellations)) {
              continue;
            }
            if (servicesRunning.contains(t.getServiceCode())) {
              stopTimes.times.add(new TripTimeOnDate(t, i, pattern, serviceDate, midnight));
            }
          }
        }
      }
      ret.add(stopTimes);
    }
    return ret;
  }

  /**
   * Fetch upcoming vehicle departures from a stop for a single pattern, passing the stop for the
   * previous, current and next service date. It uses a priority queue to keep track of the next
   * departures. The queue is shared between all dates, as services from the previous service date
   * can visit the stop later than the current service date's services.
   * <p>
   * TODO: Add frequency based trips
   *
   * @param stop                         Stop object to perform the search for
   * @param pattern                      Pattern object to perform the search for
   * @param startTime                    Start time for the search.
   * @param timeRange                    Searches forward for timeRange from startTime
   * @param numberOfDeparturesPerPattern Number of departures to fetch per pattern
   * @param arrivalDeparture             Filter by arrivals, departures, or both.
   * @param includeCancellations         If the result should include those trip times where either
   *                                     the entire trip or the stop at the given stop location has
   *                                     been cancelled. Deleted trips are never returned no matter
   *                                     the value of this parameter.
   */
  List<TripTimeOnDate> stopTimesForPatternAtStop(
    StopLocation stop,
    TripPattern pattern,
    Instant startTime,
    Duration timeRange,
    int numberOfDeparturesPerPattern,
    ArrivalDeparture arrivalDeparture,
    boolean includeCancellations
  ) {
    Queue<TripTimeOnDate> pq = listTripTimeOnDatesForPatternAtStop(
      stop,
      pattern,
      startTime,
      timeRange,
      numberOfDeparturesPerPattern,
      arrivalDeparture,
      includeCancellations,
      TripTimeOnDate.compareByDeparture(),
      null,
      SearchOptions.NONE
    );

    return new ArrayList<>(pq);
  }

  private static List<StopTimesInPattern> getStopTimesInPattern(
    TripPattern pattern,
    Queue<TripTimeOnDate> pq
  ) {
    List<StopTimesInPattern> result = new ArrayList<>();
    if (!pq.isEmpty()) {
      StopTimesInPattern stopTimes = new StopTimesInPattern(pattern);
      while (!pq.isEmpty()) {
        stopTimes.times.add(0, pq.poll());
      }
      result.add(stopTimes);
    }
    return result;
  }

  private Queue<TripTimeOnDate> listTripTimeOnDatesForPatternAtStop(
    StopLocation stop,
    TripPattern pattern,
    Instant startTime,
    Duration timeRange,
    int numberOfDeparturesPerPattern,
    ArrivalDeparture arrivalDeparture,
    boolean includeCancellations,
    Comparator<TripTimeOnDate> sortOrder,
    @Nullable Matcher<TripTimeOnDate> tripTimeOnDateMatcher,
    SearchOptions options
  ) {
    ZoneId zoneId = transitService.getTimeZone();

    // The bounded priority Q is used to keep a sorted short list of trip times. We can not
    // rely on the trip times to be in order because of real-time updates. This code can
    // probably be optimized, and the trip search in the Raptor search does almost the same
    // thing. This is not part of a routing request, but is a used frequently in some
    // operation like Entur for "departure boards" (apps, widgets, screens on platforms, and
    // hotel lobbies). Setting the numberOfDeparturesPerPattern and timeRange to a big number for a
    // transit hub could result in a DOS attack, but there are probably other more effective
    // ways to do it.
    //
    MinMaxPriorityQueue<TripTimeOnDate> pq = MinMaxPriorityQueue.orderedBy(sortOrder)
      .maximumSize(numberOfDeparturesPerPattern)
      .create();

    int timeRangeSeconds = (int) timeRange.toSeconds();
    int maxTripSpanDays = pattern.getScheduledTimetable().getMaxTripSpanDays();

    // The `maxTripSpanDays + 1` is used to "overselect" the running-dates to account for up to
    // 24h delays. This had a performance overhead of ~25% (Bergen, Norway), so we check if there are delays
    // in the loop below and remove the extra day if not.
    var runningDates = calculateRunningDates(startTime, timeRange, zoneId, maxTripSpanDays + 1);
    var firstDay = runningDates.getFirst();

    for (LocalDate serviceDate : runningDates) {
      Timetable timetable = transitService.findTimetable(pattern, serviceDate);

      // Skip the first running date if the maxTripSpanDays is the same for the scheduled
      // and the realtime timetable. We overselected the runing dates in case the realtime
      // timetable was delayed into the next service-day. Note! If no realtime data exist this
      // check is true, and the first running date is skiped.
      if (firstDay == serviceDate && maxTripSpanDays == timetable.getMaxTripSpanDays()) {
        continue;
      }

      var serviceDateMidnight = ServiceDateUtils.asStartOfService(serviceDate, zoneId);
      int secondsSinceMidnight = ServiceDateUtils.secondsSinceStartOfService(
        serviceDateMidnight,
        ZonedDateTime.ofInstant(startTime, zoneId)
      );
      var servicesRunning = transitService.getServiceCodesRunningForDate(serviceDate);

      var window = new TimeWindow(
        secondsSinceMidnight,
        secondsSinceMidnight + timeRangeSeconds,
        options.timeWindowEndExclusive()
      );

      List<StopLocation> stops = pattern.getStops();
      for (int stopPos = 0; stopPos < stops.size(); stopPos++) {
        StopLocation currStop = stops.get(stopPos);
        if (currStop == stop) {
          if (skipByPickUpDropOff(pattern, arrivalDeparture, stopPos, options)) {
            continue;
          }
          if (skipByStopCancellation(pattern, includeCancellations, stopPos)) {
            continue;
          }

          for (TripTimes<?> tripTimes : timetable.getTripTimes()) {
            if (!servicesRunning.contains(tripTimes.getServiceCode())) {
              continue;
            }
            TripTimeOnDate tripTimeOnDate;
            if (tripTimes.isDeleted() && options.includeMovedCalls()) {
              tripTimeOnDate = findMovedCall(
                pattern,
                stopPos,
                tripTimes.getTrip(),
                serviceDate,
                serviceDateMidnight.toInstant(),
                arrivalDeparture,
                includeCancellations,
                window,
                options
              );
            } else if (
              !TripTimesHelper.skipByTripCancellationOrDeletion(tripTimes, includeCancellations) &&
              !skipByCanceledStopInTripTimes(tripTimes, stopPos, includeCancellations, options) &&
              isInTimeWindow(tripTimes, pattern, stopPos, arrivalDeparture, window, options)
            ) {
              tripTimeOnDate = new TripTimeOnDate(
                tripTimes,
                stopPos,
                pattern,
                serviceDate,
                serviceDateMidnight.toInstant()
              );
            } else {
              continue;
            }
            if (
              tripTimeOnDate != null &&
              (tripTimeOnDateMatcher == null || tripTimeOnDateMatcher.match(tripTimeOnDate))
            ) {
              pq.add(tripTimeOnDate);
            }
          }
          // TODO Add back support for frequency entries
        }
      }
    }
    return pq;
  }

  /**
   * Find the call of a trip that a real-time update moved from the given scheduled pattern to a
   * new pattern, for example because of a platform change. Returns {@code null} if the trip was
   * deleted rather than moved, if the call is at one of the requested stops in the new pattern
   * (it is found there), or if the call in the new pattern is not of the requested type, canceled
   * when cancellations are not included, or outside the time window.
   */
  @Nullable
  private TripTimeOnDate findMovedCall(
    TripPattern scheduledPattern,
    int scheduledStopPos,
    Trip trip,
    LocalDate serviceDate,
    Instant midnight,
    ArrivalDeparture arrivalDeparture,
    boolean includeCancellations,
    TimeWindow window,
    SearchOptions options
  ) {
    var pattern = transitService.findNewTripPatternForModifiedTrip(trip.getId(), serviceDate);
    if (pattern == null) {
      return null;
    }
    var tripTimes = transitService.findTimetable(pattern, serviceDate).getTripTimes(trip);
    if (
      tripTimes == null ||
      TripTimesHelper.skipByTripCancellationOrDeletion(tripTimes, includeCancellations)
    ) {
      return null;
    }
    for (int stopPos = 0; stopPos < pattern.numberOfStops(); stopPos++) {
      var call = new TripTimeOnDate(tripTimes, stopPos, pattern, serviceDate, midnight);
      if (!call.isScheduledAt(scheduledPattern, scheduledStopPos)) {
        continue;
      }
      if (
        options.requestedStops().contains(call.getStop()) ||
        skipByPickUpDropOff(pattern, arrivalDeparture, stopPos, options) ||
        skipByStopCancellation(pattern, includeCancellations, stopPos) ||
        skipByCanceledStopInTripTimes(tripTimes, stopPos, includeCancellations, options) ||
        !isInTimeWindow(tripTimes, pattern, stopPos, arrivalDeparture, window, options)
      ) {
        return null;
      }
      return call;
    }
    return null;
  }

  /**
   * ARRIVALS: the arrival time has to be within the window. DEPARTURES: the departure time has to
   * be within the window. BOTH: either of them has to be within the window. With
   * {@link SearchOptions#singleCallTime()}, the single time of the call has to be within it.
   */
  private static boolean isInTimeWindow(
    TripTimes<?> tripTimes,
    TripPattern pattern,
    int stopPos,
    ArrivalDeparture arrivalDeparture,
    TimeWindow window,
    SearchOptions options
  ) {
    if (options.singleCallTime()) {
      return window.contains(
        usesArrivalTime(pattern, stopPos, arrivalDeparture, options)
          ? tripTimes.getArrivalTime(stopPos)
          : tripTimes.getDepartureTime(stopPos)
      );
    }
    return (
      (arrivalDeparture != ARRIVALS && window.contains(tripTimes.getDepartureTime(stopPos))) ||
      (arrivalDeparture != DEPARTURES && window.contains(tripTimes.getArrivalTime(stopPos)))
    );
  }

  /**
   * Sorts by the single time of a call, see {@link TripTimeOnDateRequest#singleCallTime()}. Calls
   * at the same time are sorted by trip and stop position to get a stable order.
   */
  private static Comparator<TripTimeOnDate> callTimeOrder(
    ArrivalDeparture arrivalDeparture,
    SearchOptions options
  ) {
    return Comparator.comparingLong((TripTimeOnDate call) -> {
      int time = usesArrivalTime(call.pattern(), call.getStopPosition(), arrivalDeparture, options)
        ? call.getRealtimeArrival()
        : call.getRealtimeDeparture();
      return call.getServiceDayMidnight() + time;
    })
      .thenComparing(call -> call.getTrip().getId())
      .thenComparingInt(TripTimeOnDate::getStopPosition);
  }

  private static boolean usesArrivalTime(
    TripPattern pattern,
    int stopPos,
    ArrivalDeparture arrivalDeparture,
    SearchOptions options
  ) {
    return arrivalDeparture == ARRIVALS || noPickup(pattern, stopPos, options);
  }

  private static boolean skipByPickUpDropOff(
    TripPattern pattern,
    ArrivalDeparture arrivalDeparture,
    int stopPos,
    SearchOptions options
  ) {
    boolean noPickup = noPickup(pattern, stopPos, options);
    boolean noDropoff = noDropoff(pattern, stopPos, options);

    if (noPickup && noDropoff) {
      return true;
    }
    if (noPickup && arrivalDeparture == DEPARTURES) {
      return true;
    }
    if (noDropoff && arrivalDeparture == ARRIVALS) {
      return true;
    }
    return false;
  }

  private static boolean skipByCanceledStopInTripTimes(
    TripTimes<?> tripTimes,
    int stopPos,
    boolean includeCancellations,
    SearchOptions options
  ) {
    return (
      options.stopCancellationsFromTripTimes() &&
      !includeCancellations &&
      tripTimes.isCanceledStop(stopPos)
    );
  }

  private static boolean noPickup(TripPattern pattern, int stopPos, SearchOptions options) {
    boolean lastStop = stopPos == pattern.numberOfStops() - 1;
    return (
      pattern.getBoardType(stopPos).is(PickDrop.NONE) || (options.respectTripEnds() && lastStop)
    );
  }

  private static boolean noDropoff(TripPattern pattern, int stopPos, SearchOptions options) {
    boolean firstStop = stopPos == 0;
    return (
      pattern.getAlightType(stopPos).is(PickDrop.NONE) || (options.respectTripEnds() && firstStop)
    );
  }

  private static boolean skipByStopCancellation(
    TripPattern pattern,
    boolean includeCancelled,
    int stopPos
  ) {
    boolean pickupCancelled = pattern.getBoardType(stopPos).is(PickDrop.CANCELLED);
    boolean dropOffCancelled = pattern.getAlightType(stopPos).is(PickDrop.CANCELLED);

    return (pickupCancelled || dropOffCancelled) && !includeCancelled;
  }

  /** A time window in seconds since the start of a service date. */
  private record TimeWindow(int start, int end, boolean endExclusive) {
    boolean contains(int time) {
      return time >= start && (endExclusive ? time < end : time <= end);
    }
  }

  /**
   * The options of a {@link TripTimeOnDateRequest} that change which calls the time-window search
   * finds. {@link #NONE} keeps the behaviour of the {@code stoptimes} lookups.
   */
  private record SearchOptions(
    Set<StopLocation> requestedStops,
    boolean includeMovedCalls,
    boolean respectTripEnds,
    boolean singleCallTime,
    boolean timeWindowEndExclusive,
    boolean stopCancellationsFromTripTimes
  ) {
    static final SearchOptions NONE = new SearchOptions(
      Set.of(),
      false,
      false,
      false,
      false,
      false
    );

    static SearchOptions of(TripTimeOnDateRequest request) {
      return new SearchOptions(
        request.stopLocations(),
        request.includeMovedCalls(),
        request.respectTripEnds(),
        request.singleCallTime(),
        request.timeWindowEndExclusive(),
        request.stopCancellationsFromTripTimes()
      );
    }
  }
}
