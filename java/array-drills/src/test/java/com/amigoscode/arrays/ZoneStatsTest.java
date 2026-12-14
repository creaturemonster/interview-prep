package com.amigoscode.arrays;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
class ZoneStatsTest {
    private List<Order> orders(String... z){ java.util.List<Order> l=new java.util.ArrayList<>(); for(int i=0;i<z.length;i++) l.add(new Order("o"+i,z[i])); return l; }
    @Test void countsInOrder() {
        assertThat(ZoneStats.ordersPerZone(orders("Mitte","Kreuzberg","Mitte"))).containsExactly(entry("Kreuzberg",1L),entry("Mitte",2L));
    }
    @Test void busiestAndTies() {
        assertThat(ZoneStats.busiestZone(orders("Wedding","Kreuzberg"))).contains("Kreuzberg");
        assertThat(ZoneStats.busiestZone(List.of())).isEmpty();
        assertThatThrownBy(()->ZoneStats.busiestZone(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(()->ZoneStats.ordersPerZone(List.of(new Order("o1",null)))).isInstanceOf(NullPointerException.class);
    }
}
