package com.amigoscode.events;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Core of an event booking system: events with capacity and requirements,
 * confirmed registrations, and a first-in-first-out waitlist per event.
 *
 * <p>Confirmed registrations and the waitlist are kept as separate
 * insertion-ordered sets per event, so duplicate checks are constant-time
 * membership tests and the waitlist head is always the longest-waiting
 * participant.
 */
public final class EventRegistration {

    private static final Set<String> SUPPORTED_SKILL_LEVELS =
            Set.of("BEGINNER", "INTERMEDIATE", "ADVANCED");

    private static final Set<String> PERSONAL_EMAIL_DOMAINS =
            Set.of("gmail.com", "yahoo.com", "hotmail.com", "outlook.com");

    private static final String BUSINESS_EMAIL = "business_email";
    private static final String SKILL_LEVEL_PREFIX = "skill_level:";

    /** Parsed, validated requirements of one event. */
    private record Requirements(boolean businessEmail, Set<String> skillLevels) {
        static final Requirements NONE = new Requirements(false, Set.of());
    }

    private static final class EventState {
        final int capacity;
        final Requirements requirements;
        final LinkedHashSet<String> confirmed = new LinkedHashSet<>();
        final LinkedHashSet<String> waitlist = new LinkedHashSet<>();

        EventState(int capacity, Requirements requirements) {
            this.capacity = capacity;
            this.requirements = requirements;
        }
    }

    private final Map<String, EventState> events = new HashMap<>();

    public boolean addEvent(String eventId, String eventType, int capacity, String requirements) {
        if (isBlank(eventId) || isBlank(eventType) || capacity <= 0) {
            return false;
        }
        if (events.containsKey(eventId)) {
            return false; // a rejected duplicate never replaces the original
        }
        Requirements parsed = parseRequirements(requirements);
        if (parsed == null) {
            return false;
        }
        events.put(eventId, new EventState(capacity, parsed));
        return true;
    }

    public int registerParticipant(String eventId, String participantId, String email, String skillLevel) {
        if (isBlank(eventId) || isBlank(participantId)) {
            return -1;
        }
        EventState event = events.get(eventId);
        if (event == null) {
            return -1;
        }
        if (!isWellFormedEmail(email) || skillLevel == null || !SUPPORTED_SKILL_LEVELS.contains(skillLevel)) {
            return -1;
        }
        if (event.confirmed.contains(participantId) || event.waitlist.contains(participantId)) {
            return -1; // already in this event, confirmed or waitlisted
        }
        if (!meetsRequirements(event.requirements, email, skillLevel)) {
            return -1;
        }
        if (event.confirmed.size() < event.capacity) {
            event.confirmed.add(participantId);
            return 0;
        }
        event.waitlist.add(participantId);
        return event.waitlist.size(); // one-based position of the new tail
    }

    public boolean cancelRegistration(String eventId, String participantId) {
        if (isBlank(eventId) || isBlank(participantId)) {
            return false;
        }
        EventState event = events.get(eventId);
        if (event == null) {
            return false;
        }
        if (event.waitlist.remove(participantId)) {
            return true; // closing the gap is automatic in an ordered set
        }
        if (!event.confirmed.remove(participantId)) {
            return false;
        }
        // A confirmed place freed up: promote the longest-waiting participant.
        if (!event.waitlist.isEmpty()) {
            String next = event.waitlist.iterator().next();
            event.waitlist.remove(next);
            event.confirmed.add(next);
        }
        return true;
    }

    public String[] findRegisteredEvents(String participantId) {
        if (isBlank(participantId)) {
            return new String[0];
        }
        List<String> result = new ArrayList<>();
        for (Map.Entry<String, EventState> entry : events.entrySet()) {
            if (entry.getValue().confirmed.contains(participantId)) {
                result.add(entry.getKey());
            }
        }
        result.sort(String::compareTo);
        return result.toArray(new String[0]); // a fresh array on every call
    }

    // ---- validation helpers ----

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * Parses the comma-separated requirements once, at event creation.
     * Returns {@code null} for anything malformed: a null string, an empty
     * token (leading, trailing or doubled comma), an unknown token, or a
     * skill-level token without a supported level. {@code ""} means no
     * requirements.
     */
    private static Requirements parseRequirements(String requirements) {
        if (requirements == null) {
            return null;
        }
        if (requirements.isEmpty()) {
            return Requirements.NONE;
        }
        boolean businessEmail = false;
        Set<String> skillLevels = new LinkedHashSet<>();
        // Limit -1 keeps trailing empty tokens, so "business_email," is caught.
        for (String rawToken : requirements.split(",", -1)) {
            String token = rawToken.trim();
            if (token.isEmpty()) {
                return null;
            }
            if (token.equals(BUSINESS_EMAIL)) {
                businessEmail = true;
            } else if (token.startsWith(SKILL_LEVEL_PREFIX)) {
                String level = token.substring(SKILL_LEVEL_PREFIX.length());
                if (!SUPPORTED_SKILL_LEVELS.contains(level)) {
                    return null;
                }
                skillLevels.add(level);
            } else {
                return null;
            }
        }
        return new Requirements(businessEmail, skillLevels);
    }

    /**
     * A well-formed email has no whitespace anywhere, exactly one {@code @},
     * and something on both sides of it.
     */
    private static boolean isWellFormedEmail(String email) {
        if (email == null || email.isEmpty()) {
            return false;
        }
        for (int i = 0; i < email.length(); i++) {
            if (Character.isWhitespace(email.charAt(i))) {
                return false;
            }
        }
        int at = email.indexOf('@');
        return at > 0 && at == email.lastIndexOf('@') && at < email.length() - 1;
    }

    private static boolean meetsRequirements(Requirements requirements, String email, String skillLevel) {
        if (requirements.businessEmail()) {
            String domain = email.substring(email.indexOf('@') + 1).toLowerCase();
            if (PERSONAL_EMAIL_DOMAINS.contains(domain)) {
                return false;
            }
        }
        // Every skill_level requirement must match exactly; with two different
        // levels required, no participant can satisfy both.
        return requirements.skillLevels().stream().allMatch(skillLevel::equals);
    }
}
