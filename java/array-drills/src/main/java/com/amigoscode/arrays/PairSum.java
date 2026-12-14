package com.amigoscode.arrays;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class PairSum {

    private PairSum() {
    }

    public static List<IndexPair> pairsWithSum(int[] nums, int k) {
        Objects.requireNonNull(nums, "nums");
        Map<Integer, List<Integer>> seen = new HashMap<>();
        List<IndexPair> result = new ArrayList<>();
        for (int j = nums.length - 1; j >= 0; j--) {
            long comp = (long) k - nums[j];
            if (comp >= Integer.MIN_VALUE && comp <= Integer.MAX_VALUE) {
                List<Integer> idxs = seen.get((int) comp);
                if (idxs != null) for (int idx : idxs) result.add(new IndexPair(j, idx));
            }
            seen.computeIfAbsent(nums[j], v -> new ArrayList<>()).add(j);
        }
        Collections.reverse(result);
        return Collections.unmodifiableList(result);
    }

    /** Stretch: count only, O(n). */
    public static long countPairs(int[] nums, int k) {
        Objects.requireNonNull(nums, "nums");
        Map<Integer, Long> seen = new HashMap<>();
        long count = 0;
        for (int v : nums) {
            long comp = (long) k - v;
            if (comp >= Integer.MIN_VALUE && comp <= Integer.MAX_VALUE) {
                count += seen.getOrDefault((int) comp, 0L);
            }
            seen.merge(v, 1L, Long::sum);
        }
        return count;
    }
}
