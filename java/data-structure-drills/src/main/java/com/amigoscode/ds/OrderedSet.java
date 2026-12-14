package com.amigoscode.ds;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

/** Task 2. A set that remembers insertion order. Duplicate push is a no-op and keeps original position. */
public final class OrderedSet<T> {
    private final LinkedHashSet<T> backing = new LinkedHashSet<>();
    public OrderedSet() {}
    @SafeVarargs
    public static <T> OrderedSet<T> of(T... values) {
        OrderedSet<T> s = new OrderedSet<>();
        for (T v : values) s.push(v);
        return s;
    }
    public boolean push(T value) { Objects.requireNonNull(value); return backing.add(value); }
    public T pop() {
        if (backing.isEmpty()) throw new NoSuchElementException();
        T last = null;
        for (T v : backing) last = v;
        backing.remove(last);
        return last;
    }
    public boolean remove(T value) { return backing.remove(value); }
    public boolean contains(T value) { return backing.contains(value); }
    public int size() { return backing.size(); }
    public boolean isEmpty() { return backing.isEmpty(); }
    public OrderedSet<T> intersect(OrderedSet<T> other) {
        Objects.requireNonNull(other);
        OrderedSet<T> result = new OrderedSet<>();
        for (T v : backing) if (other.contains(v)) result.push(v);
        return result;
    }
    public Set<T> values() { return Collections.unmodifiableSet(new LinkedHashSet<>(backing)); }
    public List<T> orderedValues() { return Collections.unmodifiableList(new ArrayList<>(backing)); }
}
