package com.amigoscode.arrays;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public final class DestinationCity {

    private DestinationCity() {
    }

    /** The city the rider ends up in: the only city with no outgoing leg. */
    public static String finalDestination(List<Leg> legs) {
        Objects.requireNonNull(legs, "legs");
        if (legs.isEmpty()) throw new IllegalArgumentException("no legs");
        Set<String> origins = new HashSet<>();
        for (Leg leg : legs) {
            Objects.requireNonNull(leg, "leg");
            Objects.requireNonNull(leg.from(), "from");
            Objects.requireNonNull(leg.to(), "to");
            origins.add(leg.from());
        }
        List<String> deadEnds = new ArrayList<>();
        for (Leg leg : legs) {
            if (!origins.contains(leg.to()) && !deadEnds.contains(leg.to())) deadEnds.add(leg.to());
        }
        return resolve(deadEnds);
    }

    /** Follow-up: the same answer, written with streams and collectors. */
    public static String finalDestinationWithStreams(List<Leg> legs) {
        Objects.requireNonNull(legs, "legs");
        if (legs.isEmpty()) throw new IllegalArgumentException("no legs");
        legs.forEach(leg -> {
            Objects.requireNonNull(leg, "leg");
            Objects.requireNonNull(leg.from(), "from");
            Objects.requireNonNull(leg.to(), "to");
        });
        Set<String> origins = legs.stream().map(Leg::from).collect(Collectors.toSet());
        List<String> deadEnds = legs.stream().map(Leg::to)
                .filter(Predicate.not(origins::contains)).distinct().toList();
        return resolve(deadEnds);
    }

    private static String resolve(List<String> deadEnds) {
        if (deadEnds.isEmpty()) {
            throw new IllegalArgumentException("loop: no destination, every city has an outgoing leg");
        }
        if (deadEnds.size() > 1) {
            throw new IllegalArgumentException("multiple destinations: " + String.join(", ", deadEnds));
        }
        return deadEnds.get(0);
    }
}
