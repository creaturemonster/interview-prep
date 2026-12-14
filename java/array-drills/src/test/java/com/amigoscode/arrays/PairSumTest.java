package com.amigoscode.arrays;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class PairSumTest {
    @Test void reportedExampleEveryPair() {
        assertThat(PairSum.pairsWithSum(new int[]{1,1,2,23,4,9,13,6,9},10))
            .containsExactly(new IndexPair(0,5),new IndexPair(0,8),new IndexPair(1,5),new IndexPair(1,8),new IndexPair(4,7));
    }
    @Test void noSelfPairAndOverflow() {
        assertThat(PairSum.pairsWithSum(new int[]{5},10)).isEmpty();
        assertThat(PairSum.pairsWithSum(new int[]{Integer.MAX_VALUE,1},Integer.MIN_VALUE)).isEmpty();
    }
    @Test void countAgrees() {
        assertThat(PairSum.countPairs(new int[]{3,3,3},6)).isEqualTo(3);
        assertThat(PairSum.countPairs(new int[]{1,1,2,23,4,9,13,6,9},10)).isEqualTo(5);
    }
    @Test void unmodifiableAndNull() {
        assertThatThrownBy(()->PairSum.pairsWithSum(new int[]{5,5},10).clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(()->PairSum.pairsWithSum(null,10)).isInstanceOf(NullPointerException.class);
    }
}
