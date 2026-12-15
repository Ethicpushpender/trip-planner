package com.anandutsav.planner.domain;

/** All enumerations of the planning domain. Names are the wire format of the REST API. */
public final class Enums {
    private Enums() {}

    public enum TripType {
        SPIRITUAL_TOUR, FAMILY_TRIP, FRIENDS_GROUP_TRIP, CORPORATE_RETREAT, ADVENTURE_TRIP, EDUCATIONAL_TRIP, RELIGIOUS_EVENT, CUSTOM_EVENT;
        public boolean spiritual() { return this == SPIRITUAL_TOUR || this == RELIGIOUS_EVENT; }
    }
    public enum BudgetTier { BUDGET, STANDARD, PREMIUM }
    public enum TransportMode { BUS, TRAIN, FLIGHT, PRIVATE_CAR, TEMPO_TRAVELLER, SELF_DRIVE }
    public enum AccommodationType { NONE, BUDGET_HOTEL, STANDARD_HOTEL, PREMIUM_HOTEL, ASHRAM_DHARAMSHALA, RESORT }
    public enum FoodPreference { VEGETARIAN, VEGAN, JAIN, GENERAL }
    public enum Pace { RELAXED, MODERATE, PACKED }
    public enum SpecialRequirement { ELDERLY_FRIENDLY, CHILD_FRIENDLY, WHEELCHAIR_ACCESSIBLE, SPIRITUAL_ACTIVITIES, ADVENTURE_ACTIVITIES }
    public enum TripStatus { DRAFT, PLANNED, CONFIRMED, COMPLETED, CANCELLED }

    public enum TimeOfDay { MORNING, AFTERNOON, EVENING }
    public enum ActivityType { TRAVEL, VISIT, MEAL, REST, CHECK_IN, CHECK_OUT, ACTIVITY, OTHER }

    public enum ExpenseCategory {
        TRANSPORTATION, ACCOMMODATION, FOOD, LOCAL_TRANSPORT, ACTIVITIES, GUIDE, MISCELLANEOUS,
        VENUE, DECORATION, SOUND_SYSTEM, PHOTOGRAPHY, GUEST_MANAGEMENT
    }
    /** How a unit amount scales with the group. */
    public enum CostBasis { FIXED, PER_PERSON, PER_DAY, PER_PERSON_PER_DAY }
    /** ESTIMATE = unverified planning number, QUOTED = vendor quotation received, CONFIRMED = booked or paid. */
    public enum CostStatus { ESTIMATE, QUOTED, CONFIRMED }
    public enum Source { AI, MANUAL }

    public enum AgeGroup { ADULT, CHILD, SENIOR }
    public enum PaymentStatus { PENDING, ADVANCE_PAID, PARTIALLY_PAID, FULLY_PAID, REFUNDED }
    public enum PaymentType { PAYMENT, REFUND }

    public enum EventType {
        SPIRITUAL_GATHERING, CORPORATE_EVENT, SEMINAR, FAMILY_CELEBRATION, RELIGIOUS_FESTIVAL, RETREAT, COMMUNITY_PROGRAM;
        public boolean spiritual() { return this == SPIRITUAL_GATHERING || this == RELIGIOUS_FESTIVAL; }
    }

    public enum InvitationStyle { SHORT, DETAILED, PROMOTIONAL }
    public enum Language { ENGLISH, HINDI, HINGLISH }
}
