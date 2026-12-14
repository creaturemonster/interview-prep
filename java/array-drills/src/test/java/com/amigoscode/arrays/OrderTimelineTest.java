package com.amigoscode.arrays;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class OrderTimelineTest {
    @Test void duplicatesAndWindows() {
        OrderTimeline t=new OrderTimeline(new long[]{100,200,200,200,300});
        assertThat(t.firstAtOrAfter(200)).hasValue(200);
        assertThat(t.firstAtOrAfter(301)).isEmpty();
        assertThat(t.countInWindow(200,201)).isEqualTo(3);
        assertThat(t.countInWindow(100,200)).isEqualTo(1);
    }
    @Test void validationAndCopy() {
        assertThatThrownBy(()->new OrderTimeline(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(()->new OrderTimeline(new long[]{2,1})).isInstanceOf(IllegalArgumentException.class);
        long[] a={100,200}; OrderTimeline t=new OrderTimeline(a); a[0]=999; assertThat(t.countInWindow(0,150)).isEqualTo(1);
        assertThatThrownBy(()->t.countInWindow(200,100)).isInstanceOf(IllegalArgumentException.class);
    }
}
