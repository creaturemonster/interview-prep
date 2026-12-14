package com.amigoscode.shortener;

/**
 * Strategy for producing candidate short codes. A candidate is only a
 * proposal: {@link UrlShortener} claims it if it is still free and asks
 * for another one when it is not, so implementations do not need to
 * guarantee uniqueness themselves.
 */
@FunctionalInterface
public interface CodeGenerator {

    /** Returns the next candidate code. */
    String next();
}
