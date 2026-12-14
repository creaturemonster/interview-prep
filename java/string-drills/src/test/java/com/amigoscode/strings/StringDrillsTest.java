package com.amigoscode.strings;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class StringDrillsTest {

    @Test
    void projectIsWiredUp() {
        assertThat(StringDrills.class).isNotNull();
    }

    // Task 1
    @Test
    void countsWordsSeparatedBySingleSpaces() {
        assertThat(StringDrills.countWords("the quick brown fox")).isEqualTo(4);
    }

    @Test
    void countWordsEdgeCases() {
        assertThat(StringDrills.countWords(null)).isZero();
        assertThat(StringDrills.countWords("")).isZero();
        assertThat(StringDrills.countWords("   ")).isZero();
        assertThat(StringDrills.countWords("a   b")).isEqualTo(2);
        assertThat(StringDrills.countWords("  hello world  ")).isEqualTo(2);
        assertThat(StringDrills.countWords("a\tb\nc")).isEqualTo(3);
        assertThat(StringDrills.countWords("Hello, world!")).isEqualTo(2);
        assertThat(StringDrills.countWords("a - b")).isEqualTo(2);
        assertThat(StringDrills.countWords("don't")).isEqualTo(1);
        assertThat(StringDrills.countWords("... !!! ?")).isZero();
        assertThat(StringDrills.countWords("abc123 x9")).isEqualTo(2);
    }

    // Task 2
    @Test
    void findAndReplacePatternExample() {
        assertThat(StringDrills.findAndReplacePattern(
                List.of("aabbcc", "aakkff", "akkffkk", "tjjiijj", "deftg"), "mnnssnn"))
                .containsExactly("akkffkk", "tjjiijj");
    }

    @Test
    void findAndReplacePatternBijectiveAndMisc() {
        assertThat(StringDrills.findAndReplacePattern(List.of("xyy"), "abb")).containsExactly("xyy");
        assertThat(StringDrills.findAndReplacePattern(List.of("xxx"), "abb")).isEmpty();
        assertThat(StringDrills.findAndReplacePattern(List.of("abc"), "xxx")).isEmpty();
        assertThat(StringDrills.findAndReplacePattern(List.of("ab", "aa"), "a")).isEmpty();
        assertThat(StringDrills.findAndReplacePattern(List.of("", "a"), "")).containsExactly("");
        // duplicates kept, new list
        List<String> in = new ArrayList<>(List.of("xyy", "xyy"));
        List<String> out = StringDrills.findAndReplacePattern(in, "abb");
        assertThat(out).containsExactly("xyy", "xyy");
        in.clear();
        assertThat(out).containsExactly("xyy", "xyy");
        assertThatNullPointerException().isThrownBy(() -> StringDrills.findAndReplacePattern(null, "a"));
        assertThatNullPointerException().isThrownBy(() -> StringDrills.findAndReplacePattern(List.of(), null));
    }

    // Task 3
    @Test
    void couldBeEqualExamples() {
        assertThat(StringDrills.couldBeEqual("A3BCD", "A6")).isTrue();
        assertThat(StringDrills.couldBeEqual("A3BCD", "A3BC1")).isTrue();
        assertThat(StringDrills.couldBeEqual("A6", "A3BC1")).isTrue();
        assertThat(StringDrills.couldBeEqual("a12", "a12")).isTrue();
        assertThat(StringDrills.couldBeEqual("A2", "ABCD")).isFalse();
        assertThat(StringDrills.couldBeEqual("A1C", "ABD")).isFalse();
        assertThat(StringDrills.couldBeEqual("A0B", "AB")).isTrue();
        assertThat(StringDrills.couldBeEqual("a", "A")).isFalse(); // case-sensitive
        assertThat(StringDrills.couldBeEqual("x1000000", "x999999y")).isTrue();
        assertThat(StringDrills.couldBeEqual("x1000000000", "x999999999y")).isTrue();
        assertThat(StringDrills.couldBeEqual("", "")).isTrue();
        assertThat(StringDrills.couldBeEqual("1", "A")).isTrue();
        assertThatNullPointerException().isThrownBy(() -> StringDrills.couldBeEqual(null, "a"));
        assertThatNullPointerException().isThrownBy(() -> StringDrills.couldBeEqual("a", null));
    }

    // Task 4
    @Test
    void validAbbreviationExamples() {
        String w = "substitution";
        assertThat(StringDrills.isValidAbbreviation(w, "s10n")).isTrue();
        assertThat(StringDrills.isValidAbbreviation(w, "su3i1u2on")).isTrue();
        assertThat(StringDrills.isValidAbbreviation(w, "12")).isTrue();
        assertThat(StringDrills.isValidAbbreviation(w, "s010n")).isFalse();
        assertThat(StringDrills.isValidAbbreviation(w, "s0ubstitution")).isFalse();
        assertThat(StringDrills.isValidAbbreviation(w, "13")).isFalse();
        assertThat(StringDrills.isValidAbbreviation(w, "s11n")).isFalse();
        assertThat(StringDrills.isValidAbbreviation(w, "s9n")).isFalse();
        assertThat(StringDrills.isValidAbbreviation("", "")).isTrue();
        assertThat(StringDrills.isValidAbbreviation(w, "99999999999999999999")).isFalse();
        assertThat(StringDrills.isValidAbbreviation(w, "substitution")).isTrue();
        assertThat(StringDrills.isValidAbbreviation(w, "substitutio")).isFalse();
        assertThatNullPointerException().isThrownBy(() -> StringDrills.isValidAbbreviation(null, "a"));
        assertThatNullPointerException().isThrownBy(() -> StringDrills.isValidAbbreviation("a", null));
    }

    // Task 5
    @Test
    void palindromeBothVersionsAgree() {
        Object[][] cases = {
                {"A man, a plan, a canal: Panama", true},
                {"race a car", false},
                {"Aa", true},
                {"", true},
                {" ", true},
                {".,!?", true},
                {"No 'x' in Nixon", true},
                {"12321", true},
                {"1231", false},
        };
        for (Object[] c : cases) {
            String s = (String) c[0];
            boolean expected = (Boolean) c[1];
            assertThat(StringDrills.isPalindrome(s)).as(s).isEqualTo(expected);
            assertThat(StringDrills.isPalindromeWithStreams(s)).as(s).isEqualTo(expected);
        }
        assertThatNullPointerException().isThrownBy(() -> StringDrills.isPalindrome(null));
        assertThatNullPointerException().isThrownBy(() -> StringDrills.isPalindromeWithStreams(null));
    }
}
