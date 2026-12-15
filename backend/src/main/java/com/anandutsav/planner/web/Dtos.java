package com.anandutsav.planner.web;

import com.anandutsav.planner.domain.Enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Request and response payloads of the REST API. */
public final class Dtos {
    private Dtos() {}

    // ---------- auth ----------
    public record RegisterRequest(@NotBlank @Size(max = 120) String name, @NotBlank @Email @Size(max = 190) String email,
                                  @NotBlank @Size(min = 8, max = 72, message = "must be 8 to 72 characters") String password) {}
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record UserInfo(Long id, String name, String email) {}
    public record AuthResponse(String token, UserInfo user) {}

    // ---------- profile ----------
    public record ProfileRequest(
            @NotBlank @Size(max = 120) String businessName, @Size(max = 200) String tagline, List<@Size(max = 80) String> services,
            @Size(max = 200) String website, @Size(max = 100) String instagram,
            @Pattern(regexp = "^$|^\\+?[0-9 ]{7,20}$", message = "must be a phone number with country code, digits only") String whatsappNumber,
            @Size(max = 30) String phone, @Email @Size(max = 190) String email, @Size(max = 500) String address,
            @Size(max = 400_000, message = "logo is too large (max about 300 KB)") @Pattern(regexp = "^$|^data:image/(png|jpeg);base64,[A-Za-z0-9+/=]+$", message = "must be a PNG or JPEG image") String logoDataUrl,
            @Pattern(regexp = "^$|^#[0-9a-fA-F]{6}$", message = "must be a hex colour like #7a1f3d") String primaryColor,
            @Pattern(regexp = "^$|^#[0-9a-fA-F]{6}$", message = "must be a hex colour like #e9a23b") String accentColor,
            @Size(max = 8000) String defaultTerms, @Size(max = 2000) String invitationFooter, @Size(max = 60) String defaultGreeting,
            @Min(0) @Max(100) double defaultAdvancePercent, @Min(0) @Max(100) double defaultContingencyPercent) {}

    // ---------- trips ----------
    public record TripRequest(
            @NotBlank @Size(max = 150) String name, @NotBlank @Size(max = 150) String destination, @NotBlank @Size(max = 150) String startLocation,
            @NotNull TripType tripType, @NotNull LocalDate departureDate, @NotNull LocalDate returnDate,
            @Min(1) @Max(5000) int participants, @Min(0) int children, @Min(0) int seniors,
            @PositiveOrZero BigDecimal totalBudget, @PositiveOrZero BigDecimal perPersonBudget, BudgetTier budgetTier,
            List<TransportMode> transportModes, AccommodationType accommodationType, FoodPreference foodPreference, Pace pace,
            List<SpecialRequirement> specialRequirements, @Size(max = 2000) String additionalInstructions,
            @Positive @Max(10000) Double distanceKm, @Size(max = 200) String meetingPoint, TripStatus status, Boolean branded,
            @Min(0) @Max(100) Double contingencyPercent, @Min(0) @Max(100) Double advancePercent) {}

    public record TripSummary(Long id, String name, String destination, String startLocation, TripType tripType,
                              LocalDate departureDate, LocalDate returnDate, int durationDays, int participants, TripStatus status,
                              BigDecimal budget, BigDecimal plannedTotal, BigDecimal actualTotal, int registered, boolean generated, boolean branded) {}

    public record GenerateRequest(List<String> sections) {}

    public record ActivityRequest(@NotNull TimeOfDay timeOfDay, @Size(max = 20) String startTime, @Min(0) @Max(1440) int durationMinutes,
                                  @NotBlank @Size(max = 200) String title, @Size(max = 1500) String description, ActivityType type,
                                  @Size(max = 200) String travelTimeFromPrevious, boolean needsConfirmation, @Size(max = 500) String confirmationNote) {}
    public record DayRequest(@Size(max = 200) String title, @Size(max = 200) String location, @Size(max = 1000) String mealSuggestions,
                             @Size(max = 1000) String accommodationSuggestion, @Size(max = 2000) String travelNotes,
                             @NotNull List<@Valid ActivityRequest> activities) {}
    public record ItineraryRequest(@NotNull List<@Valid DayRequest> days) {}

    public record ExpenseRequest(@NotNull ExpenseCategory category, @NotBlank @Size(max = 300) String description, @NotNull CostBasis basis,
                                 @NotNull @PositiveOrZero BigDecimal unitAmount, @PositiveOrZero BigDecimal quotedAmount,
                                 @PositiveOrZero BigDecimal actualAmount, CostStatus status, Long vendorId, @Size(max = 1000) String notes) {}

    public record TransportRequest(@NotBlank @Size(max = 80) String vehicleType, @Min(1) @Max(500) int vehiclesRequired, @Min(0) int seatsPerVehicle,
                                   @PositiveOrZero Double distanceKm, @Size(max = 200) String estimatedDuration, @PositiveOrZero BigDecimal estimatedCost,
                                   @Size(max = 500) String costBasis, @Size(max = 500) String luggageNote, @Size(max = 500) String convenienceNote,
                                   boolean selected, CostStatus status, @Size(max = 150) String vendorName, @Size(max = 150) String vendorContact,
                                   @PositiveOrZero BigDecimal quotedCost) {}

    public record StayRequest(@NotBlank @Size(max = 150) String name, @Size(max = 40) String stayType, @Size(max = 300) String locationHint,
                              @Min(0) @Max(5000) int roomsRequired, @Size(max = 100) String sharing, @PositiveOrZero BigDecimal roomCostPerNight,
                              @Min(0) @Max(365) int nights, @Size(max = 500) String accessibilityNote, @Size(max = 500) String distanceNote,
                              boolean selected, CostStatus status, @Size(max = 150) String vendorName, @Size(max = 150) String vendorContact,
                              @PositiveOrZero BigDecimal quotedCost) {}

    public record PackingRequest(@NotBlank @Size(max = 60) String category, @NotBlank @Size(max = 200) String name, @Size(max = 300) String note, boolean packed) {}

    public record ParticipantRequest(@NotBlank @Size(max = 120) String name,
                                     @Pattern(regexp = "^$|^\\+?[0-9 -]{7,20}$", message = "must be a valid phone number") String mobile,
                                     @Email @Size(max = 190) String email, AgeGroup ageGroup, @Size(max = 200) String emergencyContact,
                                     PaymentStatus paymentStatus, boolean confirmed, @PositiveOrZero BigDecimal amountDue,
                                     @Size(max = 500) String specialRequirements) {}

    public record PaymentRequest(@NotNull @Positive BigDecimal amount, PaymentType type, @Size(max = 40) String method, LocalDate paidOn, @Size(max = 300) String note) {}

    public record ParticipantStats(int total, int confirmed, int pending, BigDecimal collected, BigDecimal due, BigDecimal outstanding) {}

    public record InvitationRequest(@NotNull InvitationStyle style, @NotNull Language language, boolean branded, @Size(max = 60) String greeting,
                                    @PositiveOrZero Double pricePerPerson, List<@Size(max = 200) String> inclusions, List<@Size(max = 200) String> exclusions,
                                    @Size(max = 200) String meetingPoint, @Size(max = 200) String contact, @Size(max = 300) String registration, int variant) {}
    public record InvitationUpdate(@NotBlank @Size(max = 6000) String message) {}

    // ---------- events ----------
    public record EventRequest(@NotBlank @Size(max = 150) String name, @NotNull EventType eventType, @NotNull LocalDate eventDate,
                               @Pattern(regexp = "^$|^([01]\\d|2[0-3]):[0-5]\\d$", message = "must be HH:mm") String startTime,
                               @NotBlank @Size(max = 250) String venue, @Min(1) @Max(100000) int attendees,
                               @DecimalMin("0.5") @DecimalMax("72") double durationHours, @PositiveOrZero BigDecimal budget,
                               @Size(max = 2000) String notes, TripStatus status, Boolean branded,
                               @Min(0) @Max(100) Double contingencyPercent, @Min(0) @Max(100) Double advancePercent) {}
    public record ScheduleItemRequest(@Pattern(regexp = "^$|^([01]\\d|2[0-3]):[0-5]\\d$", message = "must be HH:mm") String startTime,
                                      @Min(0) @Max(1440) int durationMinutes, @NotBlank @Size(max = 200) String title,
                                      @Size(max = 1000) String description, @Size(max = 30) String segment) {}
    public record ScheduleRequest(@NotNull List<@Valid ScheduleItemRequest> items) {}
    public record TaskRequest(@NotBlank @Size(max = 60) String category, @NotBlank @Size(max = 250) String title, boolean done) {}
    public record EventSummary(Long id, String name, EventType eventType, LocalDate eventDate, String startTime, String venue, int attendees,
                               TripStatus status, BigDecimal budget, BigDecimal plannedTotal, boolean generated) {}

    public record VendorRequest(@NotBlank @Size(max = 150) String name, @Size(max = 60) String category, @Size(max = 30) String phone,
                                @Email @Size(max = 190) String email, @Size(max = 1000) String notes) {}

    // ---------- dashboard ----------
    public record CalendarEntry(String kind, Long id, String name, LocalDate start, LocalDate end) {}
    public record Dashboard(int totalTrips, int upcomingTrips, int completedTrips, int totalParticipants, BigDecimal totalPlannedBudget,
                            BigDecimal totalEstimatedCost, BigDecimal totalActualExpenses, BigDecimal averageCostPerParticipant,
                            int totalEvents, List<TripSummary> recentTrips, List<EventSummary> upcomingEvents, List<CalendarEntry> calendar) {}
}
