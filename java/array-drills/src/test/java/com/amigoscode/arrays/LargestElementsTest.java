package com.amigoscode.arrays;

import org.junit.jupiter.api.Test;
import java.util.OptionalInt;
import static org.assertj.core.api.Assertions.*;

class LargestElementsTest {
    @Test void projectIsWiredUp() { assertThat(LargestElements.class).isNotNull(); }
    @Test void findsTheLargestElement() { assertThat(LargestElements.largest(new int[]{3,9,-2,7})).isEqualTo(9); }
    @Test void secondLargestDistinct() {
        assertThat(LargestElements.secondLargest(new int[]{5,5,3})).hasValue(3);
        assertThat(LargestElements.secondLargest(new int[]{7,7})).isEqualTo(OptionalInt.empty());
        assertThat(LargestElements.secondLargest(new int[]{Integer.MIN_VALUE,5})).hasValue(Integer.MIN_VALUE);
    }
    @Test void kthLargestCountsDuplicatesAndDoesNotMutate() {
        int[] a={5,5,3}; assertThat(LargestElements.kthLargest(a,2)).isEqualTo(5); assertThat(a).containsExactly(5,5,3);
        assertThatThrownBy(()->LargestElements.kthLargest(a,4)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void rejectsNullAndEmpty() {
        assertThatThrownBy(()->LargestElements.largest(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(()->LargestElements.largest(new int[0])).isInstanceOf(IllegalArgumentException.class);
    }
}
