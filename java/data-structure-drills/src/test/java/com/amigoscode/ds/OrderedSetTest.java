package com.amigoscode.ds;
import org.junit.jupiter.api.Test;
import java.util.NoSuchElementException;
import static org.assertj.core.api.Assertions.*;
class OrderedSetTest {
    @Test void popReturnsTheLastInsertedValue(){OrderedSet<String> s=new OrderedSet<>();s.push("a");s.push("b");s.push("c");assertThat(s.pop()).isEqualTo("c");assertThat(s.pop()).isEqualTo("b");assertThat(s.orderedValues()).containsExactly("a");}
    @Test void duplicatePushNoOp(){OrderedSet<String> s=OrderedSet.of("a","b");assertThat(s.push("a")).isFalse();assertThat(s.orderedValues()).containsExactly("a","b");}
    @Test void popEmptyThrows(){assertThatThrownBy(()->new OrderedSet<String>().pop()).isInstanceOf(NoSuchElementException.class);}
    @Test void pushNullThrows(){assertThatThrownBy(()->new OrderedSet<String>().push(null)).isInstanceOf(NullPointerException.class);}
    @Test void popSkipsRemovedAndRepushGoesToEnd(){OrderedSet<String> s=OrderedSet.of("a","b","c");s.remove("c");assertThat(s.pop()).isEqualTo("b");OrderedSet<String> t=OrderedSet.of("a","b","c");t.remove("a");t.push("a");assertThat(t.orderedValues()).containsExactly("b","c","a");}
    @Test void intersectKeepsThisOrderAndLeavesInputs(){OrderedSet<Integer> l=OrderedSet.of(1,2,3,4);OrderedSet<Integer> r=OrderedSet.of(4,9,2);assertThat(l.intersect(r).orderedValues()).containsExactly(2,4);assertThat(l.orderedValues()).containsExactly(1,2,3,4);assertThat(r.orderedValues()).containsExactly(4,9,2);}
    @Test void snapshotsUnmodifiableDetached(){OrderedSet<String> s=OrderedSet.of("a");var v=s.values();var o=s.orderedValues();s.push("b");assertThat(v).containsExactly("a");assertThat(o).containsExactly("a");assertThatThrownBy(()->o.add("x")).isInstanceOf(UnsupportedOperationException.class);assertThatThrownBy(()->v.add("x")).isInstanceOf(UnsupportedOperationException.class);}
}
