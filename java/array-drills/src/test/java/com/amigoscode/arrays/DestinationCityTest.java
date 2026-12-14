package com.amigoscode.arrays;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
class DestinationCityTest {
    @Test void exampleBothVersions() {
        List<Leg> legs=List.of(new Leg("London","New York"),new Leg("New York","Lima"),new Leg("Lima","Sao Paulo"));
        assertThat(DestinationCity.finalDestination(legs)).isEqualTo("Sao Paulo");
        assertThat(DestinationCity.finalDestinationWithStreams(legs)).isEqualTo("Sao Paulo");
    }
    @Test void loopAndFork() {
        assertThatThrownBy(()->DestinationCity.finalDestination(List.of(new Leg("A","B"),new Leg("B","A"))))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("loop");
        assertThatThrownBy(()->DestinationCity.finalDestinationWithStreams(List.of(new Leg("A","B"),new Leg("A","C"))))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("B").hasMessageContaining("C");
    }
    @Test void rejectsNullAndEmpty() {
        assertThatThrownBy(()->DestinationCity.finalDestination(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(()->DestinationCity.finalDestination(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->new Leg(null,"B")).isInstanceOf(NullPointerException.class);
    }
}
