package com.amigoscode.lb;

import java.util.List;

/** Pluggable selection of one address from a non-empty snapshot, in registration order. */
public interface SelectionStrategy {

    String select(List<String> addresses);
}
