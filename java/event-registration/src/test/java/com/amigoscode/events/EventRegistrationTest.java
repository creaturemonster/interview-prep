package com.amigoscode.events;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EventRegistrationTest {

    EventRegistration registration;

    @BeforeEach
    void setUp() {
        registration = new EventRegistration();
    }

    private int register(String eventId, String participantId) {
        return registration.registerParticipant(
                eventId, participantId, participantId + "@example.com", "BEGINNER");
    }

    @Test
    void projectIsWiredUp() {
        assertThat(EventRegistration.class).isNotNull();
    }

    // ---- Task 1 ----

    @Test
    void createsAnEventAndRegistersAParticipant() {
        assertThat(registration.addEvent("java-101", "WORKSHOP", 2, "")).isTrue();
        assertThat(registration.registerParticipant(
                "java-101", "alice", "alice@example.com", "BEGINNER")).isZero();
    }

    @Test
    void duplicateEventIdIsRejectedAndOriginalKept() {
        assertThat(registration.addEvent("java-101", "WORKSHOP", 1, "")).isTrue();
        assertThat(registration.addEvent("java-101", "TALK", 9, "business_email")).isFalse();
        // Original capacity 1 and no requirements still apply.
        assertThat(registration.registerParticipant("java-101", "alice", "alice@gmail.com", "BEGINNER")).isZero();
        assertThat(register("java-101", "bob")).isEqualTo(1);
    }

    @Test
    void invalidEventParametersAreRejected() {
        assertThat(registration.addEvent(null, "WORKSHOP", 2, "")).isFalse();
        assertThat(registration.addEvent(" ", "WORKSHOP", 2, "")).isFalse();
        assertThat(registration.addEvent("java-101", null, 2, "")).isFalse();
        assertThat(registration.addEvent("java-101", "WORKSHOP", 0, "")).isFalse();
        assertThat(registration.addEvent("java-101", "WORKSHOP", -3, "")).isFalse();
        assertThat(registration.addEvent("java-101", "WORKSHOP", 2, null)).isFalse();
        assertThat(registration.addEvent("java-101", "WORKSHOP", 2, "vip")).isFalse();
        assertThat(registration.addEvent("java-101", "WORKSHOP", 2, "skill_level:EXPERT")).isFalse();
        assertThat(registration.addEvent("java-101", "WORKSHOP", 2, "business_email,")).isFalse();
        // None of the rejected attempts created the event.
        assertThat(register("java-101", "alice")).isEqualTo(-1);
        assertThat(registration.addEvent("java-101", "WORKSHOP", 2, "")).isTrue();
    }

    @Test
    void businessEmailAndSkillLevelRequirementsAreAllEnforced() {
        registration.addEvent("java-101", "WORKSHOP", 5, "business_email,skill_level:INTERMEDIATE");

        assertThat(registration.registerParticipant("java-101", "a", "a@GMAIL.com", "INTERMEDIATE")).isEqualTo(-1);
        assertThat(registration.registerParticipant("java-101", "b", "b@acme.com", "BEGINNER")).isEqualTo(-1);
        assertThat(registration.registerParticipant("java-101", "c", "c@acme.com", "INTERMEDIATE")).isZero();
    }

    @Test
    void malformedEmailsAndUnsupportedSkillLevelsFail() {
        registration.addEvent("java-101", "WORKSHOP", 5, "");

        for (String email : new String[]{null, "", "alice", "@x.com", "alice@", "a@@x.com", "a b@x.com", "a@x .com"}) {
            assertThat(registration.registerParticipant("java-101", "alice", email, "BEGINNER"))
                    .as("email=%s", email).isEqualTo(-1);
        }
        assertThat(registration.registerParticipant("java-101", "alice", "alice@example.com", "EXPERT")).isEqualTo(-1);
        assertThat(registration.registerParticipant("java-101", "alice", "alice@example.com", null)).isEqualTo(-1);
        assertThat(registration.registerParticipant("nope", "alice", "alice@example.com", "BEGINNER")).isEqualTo(-1);
        // Failures consumed nothing: alice can still register.
        assertThat(registration.registerParticipant("java-101", "alice", "alice@example.com", "BEGINNER")).isZero();
    }

    // ---- Task 2 ----

    @Test
    void waitlistPositionsAreOneBasedInArrivalOrder() {
        registration.addEvent("java-101", "WORKSHOP", 2, "");
        assertThat(register("java-101", "alice")).isZero();
        assertThat(register("java-101", "bob")).isZero();
        assertThat(register("java-101", "carol")).isEqualTo(1);
        assertThat(register("java-101", "dave")).isEqualTo(2);
    }

    @Test
    void duplicatesAreRejectedWhetherConfirmedOrWaitlisted() {
        registration.addEvent("java-101", "WORKSHOP", 1, "");
        assertThat(register("java-101", "alice")).isZero();
        assertThat(register("java-101", "bob")).isEqualTo(1);

        assertThat(register("java-101", "alice")).isEqualTo(-1);
        assertThat(registration.registerParticipant("java-101", "bob", "bob@other.com", "ADVANCED")).isEqualTo(-1);
        // Positions unchanged by the repeats.
        assertThat(register("java-101", "carol")).isEqualTo(2);
        // ...but alice may still join a different event.
        registration.addEvent("kafka-201", "TALK", 1, "");
        assertThat(register("kafka-201", "alice")).isZero();
    }

    @Test
    void waitlistedParticipantsMustMeetRequirements() {
        registration.addEvent("java-101", "WORKSHOP", 1, "skill_level:ADVANCED");
        assertThat(registration.registerParticipant("java-101", "alice", "alice@example.com", "ADVANCED")).isZero();
        assertThat(registration.registerParticipant("java-101", "bob", "bob@example.com", "BEGINNER")).isEqualTo(-1);
        assertThat(registration.registerParticipant("java-101", "carol", "carol@example.com", "ADVANCED")).isEqualTo(1);
    }

    // ---- Task 3 ----

    @Test
    void cancellingAConfirmedParticipantPromotesTheOldestWaitlisted() {
        registration.addEvent("java-101", "WORKSHOP", 2, "");
        register("java-101", "alice");
        register("java-101", "bob");
        register("java-101", "carol");
        register("java-101", "dave");

        assertThat(registration.cancelRegistration("java-101", "alice")).isTrue();
        // Carol was promoted: event full again, dave still waiting at 1.
        assertThat(registration.findRegisteredEvents("carol")).containsExactly("java-101");
        assertThat(register("java-101", "erin")).isEqualTo(2);
        assertThat(registration.cancelRegistration("java-101", "alice")).isFalse();
    }

    @Test
    void cancellingAWaitlistedParticipantClosesTheGapAndPromotesNobody() {
        registration.addEvent("java-101", "WORKSHOP", 1, "");
        register("java-101", "alice");
        register("java-101", "bob");
        register("java-101", "carol");

        assertThat(registration.cancelRegistration("java-101", "bob")).isTrue();
        assertThat(registration.findRegisteredEvents("carol")).isEmpty();
        assertThat(register("java-101", "dave")).isEqualTo(2); // carol 1, dave 2
        assertThat(registration.cancelRegistration("java-101", "nobody")).isFalse();
        assertThat(registration.cancelRegistration("nope", "alice")).isFalse();
    }

    @Test
    void aCancelledParticipantMayRegisterAgainAtTheBackOfTheQueue() {
        registration.addEvent("java-101", "WORKSHOP", 1, "");
        register("java-101", "alice");
        register("java-101", "bob");

        assertThat(registration.cancelRegistration("java-101", "alice")).isTrue(); // bob promoted
        assertThat(register("java-101", "alice")).isEqualTo(1);
    }

    // ---- Task 4 ----

    @Test
    void findRegisteredEventsReturnsConfirmedOnlySortedNaturally() {
        for (String eventId : new String[]{"event-2", "event-10", "Zeta", "alpha"}) {
            registration.addEvent(eventId, "WORKSHOP", 1, "");
            register(eventId, "alice");
        }
        registration.addEvent("full-1", "WORKSHOP", 1, "");
        register("full-1", "bob");
        register("full-1", "alice"); // waitlisted only: must not appear

        assertThat(registration.findRegisteredEvents("alice"))
                .containsExactly("Zeta", "alpha", "event-10", "event-2");
    }

    @Test
    void findRegisteredEventsHandlesUnknownAndBlankAndReturnsACopy() {
        assertThat(registration.findRegisteredEvents("nobody")).isEmpty();
        assertThat(registration.findRegisteredEvents(null)).isEmpty();
        assertThat(registration.findRegisteredEvents(" ")).isEmpty();

        registration.addEvent("java-101", "WORKSHOP", 1, "");
        register("java-101", "alice");
        String[] first = registration.findRegisteredEvents("alice");
        first[0] = "tampered";
        assertThat(registration.findRegisteredEvents("alice")).containsExactly("java-101");

        registration.cancelRegistration("java-101", "alice");
        assertThat(registration.findRegisteredEvents("alice")).isEmpty();
    }
}
