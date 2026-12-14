package com.amigoscode.shortener;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * In-memory URL shortener.
 *
 * <p>Two maps, one atomic operation. {@code codeByUrl.computeIfAbsent(url, ...)}
 * is the whole concurrency story: many threads shortening the same URL enter
 * it together, exactly one of them runs the mapping function (and therefore
 * the generator), and the rest receive its result. A {@code get} followed by
 * a {@code put} would let every thread create its own code, because the check
 * and the act are two separate operations with a gap between them.
 *
 * <p>The reverse map is claimed inside that same mapping function with
 * {@code putIfAbsent}, so a code can never be handed out before
 * {@link #expand(String)} can resolve it, and two different URLs can never
 * end up sharing a code: the loser of a race for a candidate code simply
 * asks the generator for another one. Retries are bounded so a generator
 * that only produces taken codes fails fast instead of looping forever.
 */
public final class UrlShortener {

    static final int MAX_ATTEMPTS = 100;

    private final CodeGenerator generator;
    private final ConcurrentMap<String, String> codeByUrl = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, String> urlByCode = new ConcurrentHashMap<>();

    public UrlShortener() {
        this(new Base62CounterGenerator());
    }

    public UrlShortener(CodeGenerator generator) {
        this.generator = Objects.requireNonNull(generator, "generator must not be null");
    }

    /**
     * Returns the short code for {@code longUrl}, creating it on first use.
     * Shortening the same URL again (ignoring surrounding whitespace)
     * returns the same code.
     *
     * @throws IllegalArgumentException if the URL is null, blank, or is not
     *                                  an absolute http/https URL with a host
     * @throws IllegalStateException    if no free code can be found within
     *                                  {@value #MAX_ATTEMPTS} attempts
     */
    public String shorten(String longUrl) {
        String url = normalise(longUrl);
        return codeByUrl.computeIfAbsent(url, key -> claimCode(key));
    }

    /** Returns the original URL for {@code code}, or empty if unknown. */
    public Optional<String> expand(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(urlByCode.get(code));
    }

    /**
     * Generates candidate codes until one is successfully claimed in the
     * reverse map. Runs inside {@code computeIfAbsent} for the URL, so it
     * executes at most once per URL no matter how many threads race.
     */
    private String claimCode(String url) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            String candidate = generator.next();
            if (candidate == null || candidate.isEmpty()) {
                continue; // a code that cannot be used counts as a failed attempt
            }
            if (urlByCode.putIfAbsent(candidate, url) == null) {
                return candidate;
            }
        }
        throw new IllegalStateException("no free code after " + MAX_ATTEMPTS + " attempts");
    }

    /**
     * Trims surrounding whitespace and validates the agreed rule: an
     * absolute {@code http} or {@code https} URL (scheme in any case) with
     * a host. The trimmed URL is returned unchanged otherwise, so
     * {@code expand} hands back exactly what was shortened.
     */
    private static String normalise(String longUrl) {
        if (longUrl == null) {
            throw new IllegalArgumentException("url must not be null");
        }
        String url = longUrl.trim();
        if (url.isEmpty()) {
            throw new IllegalArgumentException("url must not be blank");
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("not a valid URL: " + url, e);
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw new IllegalArgumentException("url must be an absolute http or https URL: " + url);
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("url must have a host: " + url);
        }
        return url;
    }
}
