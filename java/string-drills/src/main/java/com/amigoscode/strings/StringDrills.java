package com.amigoscode.strings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;

/** Story 1 starts here. One static method per story. */
public final class StringDrills {

    private StringDrills() {
    }

    /** Story 1: how many words are in {@code text}. A word is a run of
     *  non-whitespace characters containing at least one letter or digit. */
    public static int countWords(String text) {
        if (text == null) {
            return 0;
        }
        int count = 0;
        boolean inRun = false;
        boolean runHasLetterOrDigit = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) {
                if (inRun && runHasLetterOrDigit) {
                    count++;
                }
                inRun = false;
                runHasLetterOrDigit = false;
            } else {
                inRun = true;
                if (Character.isLetterOrDigit(c)) {
                    runHasLetterOrDigit = true;
                }
            }
        }
        if (inRun && runHasLetterOrDigit) {
            count++;
        }
        return count;
    }

    /** Story 2: the words that match {@code pattern} letter for letter, in input order. */
    public static List<String> findAndReplacePattern(List<String> words, String pattern) {
        Objects.requireNonNull(words);
        Objects.requireNonNull(pattern);
        List<Integer> patternCode = encode(pattern);
        List<String> result = new ArrayList<>();
        for (String word : words) {
            Objects.requireNonNull(word);
            if (word.length() == pattern.length() && encode(word).equals(patternCode)) {
                result.add(word);
            }
        }
        return result;
    }

    /** First-appearance numbering: "mnnssnn" -> [0,1,1,2,2,1,1]. Equal codes iff bijective mapping. */
    private static List<Integer> encode(String s) {
        Map<Character, Integer> ids = new HashMap<>();
        List<Integer> code = new ArrayList<>(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            Integer id = ids.get(c);
            if (id == null) {
                id = ids.size();
                ids.put(c, id);
            }
            code.add(id);
        }
        return code;
    }

    /** Story 3: could two OCR-damaged strings ("A3BCD" = A, 3 unknowns, BCD) be the same?
     *  Two pointers with pending-unknown counters; never expands the strings. */
    public static boolean couldBeEqual(String first, String second) {
        Objects.requireNonNull(first);
        Objects.requireNonNull(second);
        int i = 0, j = 0;
        long pendingFirst = 0, pendingSecond = 0;
        int n1 = first.length(), n2 = second.length();
        while (true) {
            if (i < n1 && Character.isDigit(first.charAt(i))) {
                long v = 0;
                while (i < n1 && Character.isDigit(first.charAt(i))) {
                    v = v * 10 + (first.charAt(i) - '0');
                    i++;
                }
                pendingFirst += v;
                continue;
            }
            if (j < n2 && Character.isDigit(second.charAt(j))) {
                long v = 0;
                while (j < n2 && Character.isDigit(second.charAt(j))) {
                    v = v * 10 + (second.charAt(j) - '0');
                    j++;
                }
                pendingSecond += v;
                continue;
            }
            if (pendingFirst > 0 && pendingSecond > 0) {
                long cancel = Math.min(pendingFirst, pendingSecond);
                pendingFirst -= cancel;
                pendingSecond -= cancel;
                continue;
            }
            if (pendingFirst > 0) {
                if (j >= n2) return false;
                pendingFirst--;
                j++;
                continue;
            }
            if (pendingSecond > 0) {
                if (i >= n1) return false;
                pendingSecond--;
                i++;
                continue;
            }
            if (i >= n1 && j >= n2) return true;
            if (i >= n1 || j >= n2) return false;
            if (first.charAt(i) != second.charAt(j)) return false;
            i++;
            j++;
        }
    }

    /** Story 4: is {@code abbr} a valid abbreviation of {@code word}? ("s10n" abbreviates "substitution") */
    public static boolean isValidAbbreviation(String word, String abbr) {
        Objects.requireNonNull(word);
        Objects.requireNonNull(abbr);
        int i = 0, j = 0;
        int n = word.length(), m = abbr.length();
        while (j < m) {
            char c = abbr.charAt(j);
            if (Character.isDigit(c)) {
                if (c == '0') return false;
                long v = 0;
                while (j < m && Character.isDigit(abbr.charAt(j))) {
                    v = v * 10 + (abbr.charAt(j) - '0');
                    if (v > n) return false;
                    j++;
                }
                i += (int) v;
                if (i > n) return false;
            } else {
                if (i >= n || word.charAt(i) != c) return false;
                i++;
                j++;
            }
        }
        return i == n;
    }

    /** Story 5: two pointers, O(1) extra space. Ship this for hot paths / huge inputs. */
    public static boolean isPalindrome(String text) {
        Objects.requireNonNull(text);
        int lo = 0, hi = text.length() - 1;
        while (lo < hi) {
            while (lo < hi && !Character.isLetterOrDigit(text.charAt(lo))) lo++;
            while (lo < hi && !Character.isLetterOrDigit(text.charAt(hi))) hi--;
            if (Character.toLowerCase(text.charAt(lo)) != Character.toLowerCase(text.charAt(hi))) {
                return false;
            }
            lo++;
            hi--;
        }
        return true;
    }

    /** Story 5 follow-up: streams/lambdas version. O(n) extra space (copies cleaned chars). */
    public static boolean isPalindromeWithStreams(String text) {
        Objects.requireNonNull(text);
        int[] c = text.chars()
                .filter(Character::isLetterOrDigit)
                .map(Character::toLowerCase)
                .toArray();
        return IntStream.range(0, c.length / 2)
                .allMatch(k -> c[k] == c[c.length - 1 - k]);
    }
}
