# Fares

## Contact Info

- Leonard Ehrenfried ([mail@leonard.io](mailto:mail@leonard.io))

## Documentation

The code in this sandbox used to be part of OTP core but to allow more experimentation - in
particular regarding GTFS Fares V2 - it was moved into a sandbox.

## Fares configuration

By default OTP will compute no fares.

If you want to compute fares according to the GTFS Fares v1 or v2 specification, you need to set the
`fares` config to `gtfs`.

```JSON
// build-config.json
{
  "fares": "gtfs"
}
```

## Fares V2

OTP experimentally supports the merged baseline plus a few extensions from the
[larger, unmerged spec](http://bit.ly/gtfs-fares).

To enable Fares V2 support, add the following to `otp-config.json`:

```json
// otp-config.json
{
  "otpFeatures": {
    "FaresV2": true
  }
}
```

### Supported Fares V2 fields

A full list of the fields that OTP supports is available in the
[Fares V2 Adoption Google Sheet](https://docs.google.com/spreadsheets/d/1jpKjz6MbCD2XPhmIP11EDi-P2jMh7x2k-oHS-pLf2vI).

### Area set predicates (experimental)

OTP also reads the
[area set predicates proposal](https://docs.google.com/document/d/1aF7huR6f_Dw-6Cxnu6QFBKfjEoDmPJcwOLk2nv2KVHM),
which is not part of the GTFS specification. It lets a fare leg rule depend on the areas a leg
passes through, not just on where it starts and ends:

- `area_sets.txt` with `area_set_id` and `area_id` groups areas into named sets.
- `fare_leg_rules.txt` gets the optional columns `contains_area_set_id`,
  `contains_any_of_area_set_id`, `contained_by_area_set_id`, `disjoint_area_set_id` and
  `contains_exactly_area_set_id`.

The predicates are evaluated on the areas of all stops of a leg: the boarding stop, the
intermediate stops and the alighting stop. A rule matches only if all its predicates hold.

OTP also supports these extensions of the proposal:

| File                 | Column                   | Meaning                                                                                                                                                                                |
| -------------------- | ------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `area_sets.txt`      | `any_of_group`           | Splits a set into groups. Used as `contains_any_of_area_set_id`, the leg must visit at least one area of every group. Rows without a group form one group of their own.                |
| `fare_leg_rules.txt` | `max_area_count`         | The leg visits at most this many areas of `area_count_area_set_id`.                                                                                                                    |
| `fare_leg_rules.txt` | `area_count_area_set_id` | The areas that `max_area_count` counts. Required with `max_area_count`.                                                                                                                |
| `fare_leg_rules.txt` | `is_bidirectional`       | `1`: the rule also matches a leg from `to_area_id` to `from_area_id`, with the same predicates. Tariffs that price a journey and its return the same way need one rule instead of two. |

A rule that refers to an area set that `area_sets.txt` does not define is dropped with an
`UnknownAreaSetId` issue, since ignoring the predicate would make the rule match more legs.
The predicates see all stops of an effective fare leg, so they also work across legs that
`fare_leg_join_rules.txt` joins.

### Fare leg join rules

OTP reads `fare_leg_join_rules.txt`. Consecutive transit legs whose transfer matches a join rule are
priced as one effective fare leg against `fare_leg_rules.txt`, and all of them get its offers:

- The first leg must use `from_network_id`, the second `to_network_id`.
- With `from_stop_id` and `to_stop_id`, the first leg must end at that stop or station and the
  second start at that stop or station. Without them, both legs must meet at the same station (or
  stop, if it has no station).
- A chain of transfers that each match a rule becomes one effective fare leg.
- As in the GTFS reference, the first leg determines the departure area and time, the last leg the
  arrival area and time, and a rule's `network_id` must be the network of every leg.

`fare_transfer_rules.txt` still evaluates the individual legs.

## Custom fare calculators

When the GTFS Fares V1 spec was not enough, some organizations have developed their own calculators
which are also part of the sandbox code.

The classes and their maintainers are as follows:

| class                                      | maintainer                                                       |
| ------------------------------------------ | ---------------------------------------------------------------- |
| HighestFareInFreeTransferWindowFareService | IBI Group ([David Emory](mailto:david.emory@ibigroup.com))       |
| AtlantaFareService                         | IBI Group ([David Emory](mailto:david.emory@ibigroup.com))       |
| CombinedInterlinedLegsFareService          | IBI Group ([David Emory](mailto:david.emory@ibigroup.com))       |
| HSLFareServiceImpl                         | HSL ([Viljami Nurminen](mailto:viljami.nurminen@cgi.com))        |
| OrcaFareService                            | IBI Group ([Daniel Heppner](mailto:daniel.heppner@ibigroup.com)) |

For more complex scenarios, it is necessary to manually configure fares using the `fares` section in
`build-config.json`.

```JSON
// build-config.json
{
  // Select the custom fare "seattle"
  "fares": "seattle"
}
```

Or this alternative form that could allow additional configuration

```JSON
// build-config.json
{
  "fares": {
	"type": "seattle"
  }
}
```

Turning the fare service _off_, this will ignore any fare data in the provided GTFS data.

```JSON
// build-config.json
{
  "fares": "off"
}
```

The current list of custom fare type is:

- `highest-fare-in-free-transfer-window` Will apply the highest observed transit fare (across all
  operators) within a free transfer window, adding to the cost if a trip is boarded outside the free
  transfer window. It accepts the following parameters:
  - `freeTransferWindow` the duration (in ISO8601-ish notation) that free transfers are possible
    after the board time of the first transit leg. Default: `2h30m`.
  - `analyzeInterlinedTransfers` If true, will treat interlined transfers as actual transfers. This
    is merely a work-around for transit agencies that choose to code their fares in a route-based
    fashion instead of a zone-based fashion. Default: `false`
- `atlanta` (no parameters)
- `combine-interlined-legs` Will treat two interlined legs (those with a stay-seated transfer in
  between them) as a single leg for the purpose of fare calculation. It has a single parameter
  `mode` which controls when exactly the combination should happen:
  - `ALWAYS`: All interlined legs are combined. (default)
  - `SAME_ROUTE`: Only interlined legs whose route ID are identical are combined.
- `orca` (no parameters)
- `hop` (no parameters)
- `off` (no parameters)

## Removed fare calculators

The following calculators used to be part of the OTP codebase but since their maintainership was
unclear and no-one
[offered to maintain](https://groups.google.com/g/opentripplanner-users/c/ZPzx1lhZ9HU), they were
[removed](https://github.com/opentripplanner/OpenTripPlanner/pull/4273) in July 2022.

- SeattleFareServiceImpl
- DutchFareServiceImpl

The NYC fare calculator was removed in
[#4694](https://github.com/opentripplanner/OpenTripPlanner/pull/4694).

The `MultipleFareService` was removed in
[#5100](https://github.com/opentripplanner/OpenTripPlanner/pull/5100).

The `SFBayFareServiceImpl` and `TimeBasedVehicleRentalFareService` were removed in
[#5145](https://github.com/opentripplanner/OpenTripPlanner/pull/5145).

If you were using these calculators, you're welcome to re-add them to the code base and become their
maintainer.

## Changelog

- Initial move into sandbox [#4241](https://github.com/opentripplanner/OpenTripPlanner/pull/4241)
- Add HighestFareInFreeTransferWindowFareService
  [#4267](https://github.com/opentripplanner/OpenTripPlanner/pull/4267)
- Add Fares V2 [#4338](https://github.com/opentripplanner/OpenTripPlanner/pull/4338)
- Add CombineInterlinedLegsFareService
  [#4509](https://github.com/opentripplanner/OpenTripPlanner/pull/4509)
