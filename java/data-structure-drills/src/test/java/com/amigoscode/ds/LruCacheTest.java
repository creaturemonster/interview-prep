package com.amigoscode.ds;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class LruCacheTest {
    @Test void evictsTheLeastRecentlyUsedKey(){LruCache<Integer,Integer> c=new LruCache<>(2);c.put(1,1);c.put(2,2);assertThat(c.get(1)).contains(1);c.put(3,3);assertThat(c.get(2)).isEmpty();c.put(4,4);assertThat(c.get(1)).isEmpty();assertThat(c.get(3)).contains(3);assertThat(c.get(4)).contains(4);}
    @Test void rejectsCapacityAndNulls(){assertThatThrownBy(()->new LruCache<>(0)).isInstanceOf(IllegalArgumentException.class);LruCache<String,String> c=new LruCache<>(1);assertThatThrownBy(()->c.put(null,"v")).isInstanceOf(NullPointerException.class);assertThatThrownBy(()->c.put("k",null)).isInstanceOf(NullPointerException.class);assertThatThrownBy(()->c.get(null)).isInstanceOf(NullPointerException.class);}
    @Test void updateExistingDoesNotEvict(){LruCache<String,Integer> c=new LruCache<>(2);c.put("a",1);c.put("b",2);c.put("a",10);assertThat(c.size()).isEqualTo(2);assertThat(c.get("a")).contains(10);assertThat(c.get("b")).contains(2);}
    @Test void recencyAndMiss(){LruCache<String,Integer> c=new LruCache<>(3);c.put("a",1);c.put("b",2);c.put("c",3);c.get("a");assertThat(c.keysByRecency()).containsExactly("a","c","b");c.get("zzz");assertThat(c.keysByRecency()).containsExactly("a","c","b");}
}
