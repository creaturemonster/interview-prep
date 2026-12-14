package com.amigoscode.arrays;

import java.util.Objects;
import java.util.OptionalInt;
import java.util.PriorityQueue;

/** Story 1: largest, second largest (distinct), kth largest (duplicates counted). */
public final class LargestElements {

    private LargestElements() {
    }

    public static int largest(int[] nums) {
        Objects.requireNonNull(nums, "nums");
        if (nums.length == 0) throw new IllegalArgumentException("empty array");
        int max = nums[0];
        for (int i = 1; i < nums.length; i++) if (nums[i] > max) max = nums[i];
        return max;
    }

    public static OptionalInt secondLargest(int[] nums) {
        Objects.requireNonNull(nums, "nums");
        if (nums.length == 0) throw new IllegalArgumentException("empty array");
        int max = nums[0];
        int second = 0;
        boolean hasSecond = false;
        for (int i = 1; i < nums.length; i++) {
            int v = nums[i];
            if (v > max) { second = max; hasSecond = true; max = v; }
            else if (v < max && (!hasSecond || v > second)) { second = v; hasSecond = true; }
        }
        return hasSecond ? OptionalInt.of(second) : OptionalInt.empty();
    }

    public static int kthLargest(int[] nums, int k) {
        Objects.requireNonNull(nums, "nums");
        if (k < 1 || k > nums.length) throw new IllegalArgumentException("k out of range: " + k);
        PriorityQueue<Integer> heap = new PriorityQueue<>();
        for (int v : nums) {
            heap.offer(v);
            if (heap.size() > k) heap.poll();
        }
        return heap.peek();
    }
}
