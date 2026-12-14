package com.amigoscode.ds;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.TreeSet;

/** Task 4. Dinner Plate Stacks (LeetCode 1172). Empty OptionalInt instead of -1. */
public final class DinnerPlates {
    private final int capacity;
    private final List<List<Integer>> stacks = new ArrayList<>();
    private final TreeSet<Integer> available = new TreeSet<>();
    public DinnerPlates(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
    }
    public void push(int value) {
        if (available.isEmpty()) {
            stacks.add(new ArrayList<>());
            available.add(stacks.size()-1);
        }
        int idx = available.first();
        List<Integer> st = stacks.get(idx);
        st.add(value);
        if (st.size() == capacity) available.remove(idx);
    }
    public OptionalInt pop() {
        trimRight();
        if (stacks.isEmpty()) return OptionalInt.empty();
        return popAtStackInternal(stacks.size()-1);
    }
    public OptionalInt popAtStack(int index) {
        if (index < 0 || index >= stacks.size()) return OptionalInt.empty();
        if (stacks.get(index).isEmpty()) return OptionalInt.empty();
        OptionalInt r = popAtStackInternal(index);
        if (index == stacks.size()-1) trimRight();
        return r;
    }
    private OptionalInt popAtStackInternal(int index) {
        List<Integer> st = stacks.get(index);
        int v = st.remove(st.size()-1);
        available.add(index);
        return OptionalInt.of(v);
    }
    private void trimRight() {
        while (!stacks.isEmpty() && stacks.get(stacks.size()-1).isEmpty()) {
            int idx = stacks.size()-1;
            stacks.remove(idx);
            available.remove(idx);
        }
    }
    int stackCount() {
        int i = stacks.size()-1;
        while (i >= 0 && stacks.get(i).isEmpty()) i--;
        return i+1;
    }
}
