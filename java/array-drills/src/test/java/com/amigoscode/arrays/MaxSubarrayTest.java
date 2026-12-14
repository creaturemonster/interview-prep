package com.amigoscode.arrays;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class MaxSubarrayTest {
    @Test void example() { assertThat(MaxSubarray.maxSubarraySum(new int[]{-2,1,-3,4,-1,2,1,-5,4})).isEqualTo(6); }
    @Test void allNegativeAndOverflow() {
        assertThat(MaxSubarray.maxSubarraySum(new int[]{-3,-1,-2})).isEqualTo(-1);
        assertThat(MaxSubarray.maxSubarraySum(new int[]{Integer.MAX_VALUE,Integer.MAX_VALUE})).isEqualTo(2L*Integer.MAX_VALUE);
    }
    @Test void indicesAndTies() {
        assertThat(MaxSubarray.maxSubarray(new int[]{-2,1,-3,4,-1,2,1,-5,4})).isEqualTo(new Subarray(6,3,6));
        assertThat(MaxSubarray.maxSubarray(new int[]{2,-2,5})).isEqualTo(new Subarray(5,2,2));
        assertThat(MaxSubarray.maxSubarray(new int[]{3,-5,3})).isEqualTo(new Subarray(3,0,0));
    }
    @Test void rejects() {
        assertThatThrownBy(()->MaxSubarray.maxSubarraySum(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(()->MaxSubarray.maxSubarraySum(new int[0])).isInstanceOf(IllegalArgumentException.class);
    }
}
