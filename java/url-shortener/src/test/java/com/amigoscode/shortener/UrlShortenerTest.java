package com.amigoscode.shortener;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlShortenerTest {

    @Test
    void projectIsWiredUp() {
        assertThat(new UrlShortener()).isNotNull();
    }

    @Nested
    class Story1ShortenAndExpand {

        @Test
        void expandsWhatItShortened() {
            UrlShortener s = new UrlShortener();
            String code = s.shorten("https://amigoscode.com/courses");
            assertThat(code).isNotBlank();
            assertThat(s.expand(code)).contains("https://amigoscode.com/courses");
        }

        @Test
        void unknownCodeIsEmpty() {
            assertThat(new UrlShortener().expand("nope")).isEmpty();
        }

        @Test
        void expandNullIsEmpty() {
            assertThat(new UrlShortener().expand(null)).isEmpty();
        }

        @Test
        void differentUrlsGetDifferentCodes() {
            UrlShortener s = new UrlShortener();
            assertThat(s.shorten("https://a.com")).isNotEqualTo(s.shorten("https://b.com"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   ", "not a url", "ftp://files.example.com",
                "amigoscode.com", "http://", "https:///no-host", "mailto:someone@example.com"})
        void rejectsInvalidInput(String input) {
            assertThatThrownBy(() -> new UrlShortener().shorten(input))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void rejectsNull() {
            assertThatThrownBy(() -> new UrlShortener().shorten(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void acceptsTheSchemeInAnyCase() {
            UrlShortener s = new UrlShortener();
            String code = s.shorten("HTTPS://amigoscode.com/courses");
            assertThat(s.expand(code)).contains("HTTPS://amigoscode.com/courses");
        }

        @Test
        void acceptsPlainHttpWithPathAndQuery() {
            UrlShortener s = new UrlShortener();
            String code = s.shorten("http://example.com/a/b?x=1&y=2");
            assertThat(s.expand(code)).contains("http://example.com/a/b?x=1&y=2");
        }
    }

    @Nested
    class Story2Idempotent {

        @Test
        void sameUrlSameCode() {
            UrlShortener s = new UrlShortener();
            assertThat(s.shorten("https://amigoscode.com"))
                    .isEqualTo(s.shorten("https://amigoscode.com"));
        }

        @Test
        void surroundingWhitespaceDoesNotCreateASecondCode() {
            UrlShortener s = new UrlShortener();
            assertThat(s.shorten("https://amigoscode.com"))
                    .isEqualTo(s.shorten("  https://amigoscode.com "));
            assertThat(s.expand(s.shorten("  https://amigoscode.com ")))
                    .contains("https://amigoscode.com");
        }
    }

    @Nested
    class Story3Strategies {

        @Test
        void base62EncodesLikeAnOdometer() {
            assertThat(Base62CounterGenerator.encode(0)).isEqualTo("0");
            assertThat(Base62CounterGenerator.encode(9)).isEqualTo("9");
            assertThat(Base62CounterGenerator.encode(10)).isEqualTo("a");
            assertThat(Base62CounterGenerator.encode(35)).isEqualTo("z");
            assertThat(Base62CounterGenerator.encode(36)).isEqualTo("A");
            assertThat(Base62CounterGenerator.encode(61)).isEqualTo("Z");
            assertThat(Base62CounterGenerator.encode(62)).isEqualTo("10");
            assertThat(Base62CounterGenerator.encode(100)).isEqualTo("1C");
            assertThat(Base62CounterGenerator.encode(3_521_614_606_207L)).isEqualTo("ZZZZZZZ");
        }

        @Test
        void encodeRejectsNegativeValues() {
            assertThatThrownBy(() -> Base62CounterGenerator.encode(-1))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void counterStrategyProducesSequentialCodes() {
            UrlShortener s = new UrlShortener(new Base62CounterGenerator(100));
            assertThat(s.shorten("https://a.com")).isEqualTo("1C");
            assertThat(s.shorten("https://b.com")).isEqualTo("1D");
        }

        @Test
        void defaultShortenerStartsCountingAtZero() {
            UrlShortener s = new UrlShortener();
            assertThat(s.shorten("https://a.com")).isEqualTo("0");
            assertThat(s.shorten("https://b.com")).isEqualTo("1");
        }

        @Test
        void randomStrategyProducesEightCharacterCodes() {
            UrlShortener s = new UrlShortener(new RandomCodeGenerator());
            assertThat(s.shorten("https://a.com")).hasSize(8).matches("[0-9a-zA-Z]+");
        }

        @Test
        void randomCodesDrawFromAll62Characters() {
            Random alwaysLast = new Random() {
                @Override
                public int nextInt(int bound) {
                    return bound - 1;
                }
            };
            assertThat(new RandomCodeGenerator(alwaysLast, 8).next()).isEqualTo("ZZZZZZZZ");

            Random alwaysFirst = new Random() {
                @Override
                public int nextInt(int bound) {
                    return 0;
                }
            };
            assertThat(new RandomCodeGenerator(alwaysFirst, 3).next()).isEqualTo("000");
        }

        @Test
        void generatorsRejectSettingsThatCannotMakeACode() {
            assertThatThrownBy(() -> new Base62CounterGenerator(-1))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new RandomCodeGenerator(new Random(), 0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new RandomCodeGenerator(new Random(), -3))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void theShortenerUsesTheGeneratorsCodeAsItIs() {
            UrlShortener s = new UrlShortener(() -> "my-code");
            assertThat(s.shorten("https://a.com")).isEqualTo("my-code");
        }

        @Test
        void aTakenCodeIsRetriedAndTheFirstOwnerKeepsIt() {
            Iterator<String> codes = List.of("x", "x", "y").iterator();
            UrlShortener s = new UrlShortener(codes::next);
            assertThat(s.shorten("https://a.com")).isEqualTo("x");
            assertThat(s.shorten("https://b.com")).isEqualTo("y");
            assertThat(s.expand("x")).contains("https://a.com");
            assertThat(s.expand("y")).contains("https://b.com");
        }

        @Test
        @Timeout(value = 5, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
        void retriesAreBounded() {
            UrlShortener s = new UrlShortener(() -> "x");
            s.shorten("https://a.com");
            assertThatThrownBy(() -> s.shorten("https://b.com"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("no free code");
            assertThat(s.expand("x")).contains("https://a.com");
        }

        @Test
        void collidingRandomCodesAreRetriedNotOverwritten() {
            UrlShortener s = new UrlShortener(new RandomCodeGenerator(new Random(42), 1));
            for (int i = 0; i < 20; i++) {
                s.shorten("https://site" + i + ".com");
            }
            for (int i = 0; i < 20; i++) {
                String code = s.shorten("https://site" + i + ".com");
                assertThat(s.expand(code)).contains("https://site" + i + ".com");
            }
        }

        @Test
        void emptyCodesFromAGeneratorAreSkipped() {
            Iterator<String> codes = List.of("", "ok").iterator();
            UrlShortener s = new UrlShortener(codes::next);
            assertThat(s.shorten("https://a.com")).isEqualTo("ok");
        }
    }
}
