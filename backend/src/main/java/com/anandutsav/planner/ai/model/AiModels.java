package com.anandutsav.planner.ai.model;

import java.util.List;

/**
 * Typed inputs and outputs of the AI operations. Every output is a plain record so the same shape is
 * used as the structured-output schema for the LLM, as the mock generator's return type and by the validator.
 */
public final class AiModels {
    private AiModels() {}

    // ---------- inputs ----------

    public record TripContext(
            String name, String destination, String startLocation, String tripType,
            String departureDate, String returnDate, int days, int nights,
            int participants, int children, int seniors,
            double totalBudget, double perPersonBudget, String budgetTier,
            List<String> transportModes, String accommodationType, String foodPreference, String pace,
            List<String> specialRequirements, String additionalInstructions,
            /** One-way distance in km; null when unknown. Never guessed by the application. */
            Double distanceKm, String distanceSource, Integer driveMinutes) {

        public boolean has(String requirement) { return specialRequirements != null && specialRequirements.contains(requirement); }
        public boolean spiritual() { return "SPIRITUAL_TOUR".equals(tripType) || "RELIGIOUS_EVENT".equals(tripType) || has("SPIRITUAL_ACTIVITIES"); }
        public boolean gentle() { return seniors > 0 || children > 0 || has("ELDERLY_FRIENDLY") || has("CHILD_FRIENDLY") || has("WHEELCHAIR_ACCESSIBLE"); }
    }

    public record InvitationContext(
            String kind, String name, String place, String startLocation, String type,
            String startDate, String endDate, int days, int nights, String startTime,
            Double pricePerPerson, List<String> inclusions, List<String> exclusions,
            String meetingPoint, String contact, String registration,
            String style, String language, String greeting,
            boolean branded, String businessName, String tagline, String website, String instagram, String footer,
            int variant) {}

    public record EventContext(String name, String eventType, String eventDate, String startTime, String venue,
                               int attendees, double durationHours, double budget, String notes) {}

    // ---------- outputs ----------

    public record TripAnalysis(String summary, String feasibility, List<String> assumptions, List<String> warnings,
                               List<String> needsConfirmation) {}

    public record ItineraryPlan(List<DayPlan> days, List<String> generalNotes) {}

    public record DayPlan(int dayNumber, String title, String location, List<ActivityPlan> activities,
                          String mealSuggestions, String accommodationSuggestion, String travelNotes) {}

    public record ActivityPlan(String timeOfDay, String startTime, int durationMinutes, String title, String description,
                               String type, String travelTimeFromPrevious, boolean needsConfirmation, String confirmationNote) {}

    public record BudgetEstimate(List<ExpenseLine> lines, List<String> notes) {}

    public record ExpenseLine(String category, String description, String basis, double unitAmount, String rationale) {}

    public record TransportPlan(List<TransportOption> options, List<String> notes) {}

    /** approxDistanceKm is 0 when the distance is unknown. */
    public record TransportOption(String vehicleType, int vehiclesRequired, int seatsPerVehicle, double approxDistanceKm,
                                  String estimatedDuration, double estimatedCost, String costBasis, String luggageNote,
                                  String convenienceNote, boolean recommended) {}

    public record StayPlan(List<StayOption> options, List<String> notes) {}

    public record StayOption(String stayType, String name, String locationHint, int roomsRequired, String sharing,
                             double approxRoomCostPerNight, int nights, String accessibilityNote, String distanceNote,
                             boolean recommended) {}

    public record PackingPlan(List<PackingEntry> items) {}

    public record PackingEntry(String category, String name, String note) {}

    public record InvitationText(String message) {}

    public record EventPlan(List<ScheduleEntry> schedule, List<ExpenseLine> budget, List<ChecklistEntry> checklist,
                            List<String> notes) {}

    public record ScheduleEntry(String startTime, int durationMinutes, String title, String description, String segment) {}

    public record ChecklistEntry(String category, String title) {}

    public record AiStatus(String mode, String provider, String model, String detail) {}
}
