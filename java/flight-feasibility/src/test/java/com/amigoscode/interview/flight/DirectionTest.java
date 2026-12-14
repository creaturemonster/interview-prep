package com.amigoscode.interview.flight;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DirectionTest {

    private static final Coordinates BARCELONA = new Coordinates(41.3851, 2.1734);
    private static final Coordinates LONDON = new Coordinates(51.5074, -0.1278);
    private static final Coordinates TOKYO = new Coordinates(35.6762, 139.6503);
    private static final Coordinates LOS_ANGELES = new Coordinates(34.0522, -118.2437);

    @Test
    void barcelonaToLondonIsWestbound() {
        assertThat(Direction.isWestbound(BARCELONA, LONDON)).isTrue();
    }

    @Test
    void londonToBarcelonaIsNotWestbound() {
        assertThat(Direction.isWestbound(LONDON, BARCELONA)).isFalse();
    }

    /** The case the naive longitude comparison gets wrong. */
    @Test
    void tokyoToLosAngelesIsNotWestbound() {
        assertThat(Direction.isWestbound(TOKYO, LOS_ANGELES)).isFalse();
    }

    @Test
    void losAngelesToTokyoIsWestbound() {
        assertThat(Direction.isWestbound(LOS_ANGELES, TOKYO)).isTrue();
    }

    @Test
    void dueSouthOnTheSameMeridianIsNotWestbound() {
        assertThat(Direction.isWestbound(BARCELONA, new Coordinates(10.0, BARCELONA.longitude()))).isFalse();
    }

    @Test
    void dueNorthOnTheSameMeridianIsNotWestbound() {
        assertThat(Direction.isWestbound(new Coordinates(10.0, 30.0), new Coordinates(50.0, 30.0))).isFalse();
    }

    @Test
    void plainEastboundIsNotWestbound() {
        assertThat(Direction.isWestbound(new Coordinates(0, 10), new Coordinates(0, 40))).isFalse();
    }

    @Test
    void plainWestboundIsWestbound() {
        assertThat(Direction.isWestbound(new Coordinates(0, 40), new Coordinates(0, 10))).isTrue();
    }
}
