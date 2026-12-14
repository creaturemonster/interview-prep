package com.amigoscode.arrays;

import java.util.Objects;

public final class MaxSubarray {

    private MaxSubarray() {
    }

    public static long maxSubarraySum(int[] nums) {
        return maxSubarray(nums).sum();
    }

    /** Stretch: Kadane. Tie-break: earliest end, then shortest (handled by restarting on equal-sum extension and never replacing the global best on an equal sum). */
    public static Subarray maxSubarray(int[] nums) {
        Objects.requireNonNull(nums, "nums");
        if (nums.length == 0) throw new IllegalArgumentException("empty array");
        long curSum = nums[0];
        int curStart = 0;
        long bestSum = nums[0];
        int bestStart = 0, bestEnd = 0;
        for (int i = 1; i < nums.length; i++) {
            long extend = curSum + nums[i];
            long restart = nums[i];
            if (extend > restart) {
                curSum = extend;
            } else {
                // restart wins, or ties with extend and is shorter
                curSum = restart;
                curStart = i;
            }
            if (curSum > bestSum) {
                bestSum = curSum; bestStart = curStart; bestEnd = i;
            }
            // equal sum: keep existing best, which ends earlier
        }
        return new Subarray(bestSum, bestStart, bestEnd);
    }
}
