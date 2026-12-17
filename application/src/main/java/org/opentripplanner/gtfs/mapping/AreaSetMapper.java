package org.opentripplanner.gtfs.mapping;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.opentripplanner.core.model.id.FeedScopedId;
import org.opentripplanner.ext.fares.model.AreaSet;
import org.opentripplanner.gtfs.model.AreaSetElement;

/**
 * Maps the rows of {@code area_sets.txt} to {@link AreaSet}s, which fare leg rules then look up.
 */
class AreaSetMapper {

  private static final String NO_GROUP = "";

  private final IdFactory idFactory;
  private final Map<FeedScopedId, AreaSet> areaSets = new HashMap<>();

  AreaSetMapper(IdFactory idFactory) {
    this.idFactory = idFactory;
  }

  void map(Collection<AreaSetElement> elements) {
    var areasBySetAndGroup = new LinkedHashMap<FeedScopedId, Map<String, Set<FeedScopedId>>>();
    for (var e : elements) {
      var setId = idFactory.createId(e.getAreaSetId(), "area set");
      var areaId = idFactory.createId(e.getAreaId(), "area set's area");
      var group = Optional.ofNullable(e.getAnyOfGroup()).orElse(NO_GROUP);
      areasBySetAndGroup
        .computeIfAbsent(setId, _ -> new LinkedHashMap<>())
        .computeIfAbsent(group, _ -> new LinkedHashSet<>())
        .add(areaId);
    }
    areasBySetAndGroup.forEach((setId, groups) -> {
      var areas = groups.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
      areaSets.put(setId, new AreaSet(setId, areas, List.copyOf(groups.values())));
    });
  }

  /**
   * The area set with the given id, if {@code area_sets.txt} defines it.
   */
  Optional<AreaSet> findAreaSet(FeedScopedId id) {
    return Optional.ofNullable(areaSets.get(id));
  }
}
