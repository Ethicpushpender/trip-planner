package com.anandutsav.planner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anandutsav.planner.ai.AiGateway;
import com.anandutsav.planner.ai.AiOutputValidator;
import com.anandutsav.planner.ai.PlannerAi;
import com.anandutsav.planner.ai.mock.MockPlannerAi;
import com.anandutsav.planner.ai.model.AiModels.*;
import com.anandutsav.planner.common.Errors.AiException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AiLayerTest {
    private final AiOutputValidator validator = new AiOutputValidator();
    private final AiGateway mock = new AiGateway(new MockPlannerAi(), validator, new AiStatus("MOCK", "mock", null, ""));

    private static TripContext trip(String destination, String start, String type, int days, int people, int children, int seniors,
                                    double perPerson, String tier, List<String> modes, String stay, String pace, Double km) {
        return new TripContext("Test trip", destination, start, type, "2027-01-16", java.time.LocalDate.parse("2027-01-16").plusDays(days - 1).toString(),
                days, days - 1, people, children, seniors, perPerson * people, perPerson, tier, modes, stay, "VEGETARIAN", pace,
                seniors > 0 ? List.of("ELDERLY_FRIENDLY") : List.of(), null, km, km == null ? null : "Entered by organizer", null);
    }

    private static TripContext vrindavan() {
        return trip("Vrindavan", "Delhi", "SPIRITUAL_TOUR", 2, 25, 2, 5, 2500, "BUDGET", List.of("BUS", "TEMPO_TRAVELLER"), "ASHRAM_DHARAMSHALA", "MODERATE", 160.0);
    }

    /** Different destinations, durations, group sizes, budgets and paces all produce plans that pass validation. */
    @ParameterizedTest
    @CsvSource({
            "Vrindavan,Delhi,SPIRITUAL_TOUR,2,25,2500,BUDGET,MODERATE,160",
            "Jaipur,Delhi,FAMILY_TRIP,1,6,1500,STANDARD,RELAXED,280",
            "Goa,Mumbai,FRIENDS_GROUP_TRIP,5,12,15000,PREMIUM,PACKED,590",
            "Rishikesh,Delhi,ADVENTURE_TRIP,3,45,6000,STANDARD,PACKED,240",
            "Udaipur,Ahmedabad,CORPORATE_RETREAT,4,120,20000,PREMIUM,RELAXED,",
            "Varanasi,Lucknow,RELIGIOUS_EVENT,7,3,900,BUDGET,MODERATE,320"})
    void mockPlansAreValidAcrossInputs(String destination, String start, String type, int days, int people, double perPerson, String tier, String pace, Double km) {
        TripContext c = trip(destination, start, type, days, people, 0, 0, perPerson, tier, List.of("BUS"), "STANDARD_HOTEL", pace, km);
        assertThat(mock.analyze(c).summary()).contains(destination);
        ItineraryPlan plan = mock.itinerary(c);
        assertThat(plan.days()).hasSize(days);
        assertThat(mock.budget(c).lines()).isNotEmpty();
        assertThat(mock.transport(c).options()).isNotEmpty();
        assertThat(mock.packing(c).items()).isNotEmpty();
        StayPlan stay = mock.accommodation(c);
        assertThat(stay.options().isEmpty()).isEqualTo(days == 1);
    }

    @Test
    void mockItineraryFlagsUnverifiedStopsAndNeverNamesAttractions() {
        ItineraryPlan plan = mock.itinerary(vrindavan());
        List<ActivityPlan> visits = plan.days().stream().flatMap(d -> d.activities().stream()).filter(a -> a.type().equals("VISIT")).toList();
        assertThat(visits).isNotEmpty().allMatch(ActivityPlan::needsConfirmation);
        assertThat(plan.days().get(0).activities().get(0).title()).contains("Delhi");
        assertThat(plan.days().get(1).activities()).anyMatch(a -> a.title().startsWith("Return journey"));
        assertThat(plan.generalNotes().get(0)).contains("[Mock mode]");
    }

    @Test
    void seniorsGetRestBreaksAndFewerStops() {
        TripContext gentle = trip("Haridwar", "Delhi", "SPIRITUAL_TOUR", 3, 20, 0, 6, 4000, "STANDARD", List.of("BUS"), "STANDARD_HOTEL", "PACKED", 220.0);
        TripContext fit = trip("Haridwar", "Delhi", "SPIRITUAL_TOUR", 3, 20, 0, 0, 4000, "STANDARD", List.of("BUS"), "STANDARD_HOTEL", "PACKED", 220.0);
        assertThat(mock.itinerary(gentle).days().get(1).activities()).anyMatch(a -> a.type().equals("REST") && a.title().equals("Rest break"));
        long gentleStops = mock.itinerary(gentle).days().get(1).activities().stream().filter(a -> a.type().equals("VISIT") && a.title().contains("stop")).count();
        long fitStops = mock.itinerary(fit).days().get(1).activities().stream().filter(a -> a.type().equals("VISIT") && a.title().contains("stop")).count();
        assertThat(gentleStops).isLessThan(fitStops);
    }

    @Test
    void transportComparesBusAndTempoTravellerFor25People() {
        TransportPlan plan = mock.transport(vrindavan());
        TransportOption bus = plan.options().stream().filter(o -> o.vehicleType().startsWith("Bus")).findFirst().orElseThrow();
        TransportOption tempo = plan.options().stream().filter(o -> o.vehicleType().startsWith("Tempo")).findFirst().orElseThrow();
        assertThat(bus.vehiclesRequired()).isEqualTo(1);
        assertThat(tempo.vehiclesRequired()).isEqualTo(2);
        assertThat(bus.estimatedCost()).isPositive();
        assertThat(plan.options().stream().filter(TransportOption::recommended)).hasSize(1);
        assertThat(plan.notes()).anyMatch(n -> n.contains("Availability is not checked"));
    }

    @Test
    void unknownDistanceMeansNoInventedCostOrDuration() {
        TripContext c = trip("Somewhere", "Delhi", "FAMILY_TRIP", 2, 25, 0, 0, 3000, "STANDARD", List.of("BUS", "FLIGHT"), "STANDARD_HOTEL", "MODERATE", null);
        TransportPlan plan = mock.transport(c);
        assertThat(plan.options()).allMatch(o -> o.estimatedCost() == 0 && o.approxDistanceKm() == 0);
        assertThat(plan.options().get(0).costBasis()).contains("Not estimated");
        assertThat(mock.analyze(c).feasibility()).isEqualTo("NEEDS_REVIEW");
        assertThat(mock.itinerary(c).days().get(0).activities().get(1).confirmationNote()).contains("placeholder");
    }

    @Test
    void packingListFollowsTripTypeAndGroupMix() {
        List<String> spiritual = mock.packing(vrindavan()).items().stream().map(PackingEntry::name).toList();
        assertThat(spiritual).contains("Tulsi mala", "Tilak", "Children essentials", "Senior citizen medicines", "First aid kit", "Identity proof (original)");
        TripContext corporate = trip("Udaipur", "Delhi", "CORPORATE_RETREAT", 2, 10, 0, 0, 9000, "PREMIUM", List.of("FLIGHT"), "RESORT", "RELAXED", null);
        List<String> plain = mock.packing(corporate).items().stream().map(PackingEntry::name).toList();
        assertThat(plain).doesNotContain("Tulsi mala", "Children essentials", "Senior citizen medicines");
    }

    private static InvitationContext invite(String style, String language, boolean branded, String contact) {
        return new InvitationContext("TRIP", "Vrindavan Yatra", "Vrindavan", "Delhi", "SPIRITUAL_TOUR", "2027-01-16", "2027-01-17", 2, 1, null,
                2500.0, List.of("AC bus", "Stay"), List.of("Personal expenses"), "Kashmere Gate", contact, "Reply YES on WhatsApp",
                style, language, "Hare Krishna", branded, "AnandUtsav", "Travel and Event Planner", "https://anandutsav.in", "@anandutsav.official", null, 0);
    }

    @Test
    void invitationsInEnglishHindiAndHinglish() {
        String english = mock.invitation(invite("DETAILED", "ENGLISH", true, "+91 90000 00000")).message();
        assertThat(english).startsWith("Hare Krishna").contains("*AnandUtsav* | Travel and Event Planner", "Vrindavan Yatra", "Sat, 16 Jan 2027", "₹2,500 per person",
                "Inclusions", "AC bus", "Exclusions", "Kashmere Gate", "+91 90000 00000", "https://anandutsav.in", "@anandutsav.official");

        String hindi = mock.invitation(invite("DETAILED", "HINDI", true, null)).message();
        assertThat(hindi).contains("गंतव्य", "16 जनवरी 2027", "प्रति व्यक्ति", "शामिल नहीं", "पंजीकरण");
        assertThat(hindi).doesNotContain("संपर्क");

        String hinglish = mock.invitation(invite("PROMOTIONAL", "HINGLISH", false, null)).message();
        assertThat(hinglish).contains("Aaiye, saath chalein", "Sahyog rashi", "Wapsi");
        assertThat(hinglish).doesNotContain("AnandUtsav", "anandutsav.in");
    }

    @Test
    void shortInvitationIsShorterAndRegenerationVariesWording() {
        String detailed = mock.invitation(invite("DETAILED", "ENGLISH", true, null)).message();
        String brief = mock.invitation(invite("SHORT", "ENGLISH", true, null)).message();
        assertThat(brief.length()).isLessThan(detailed.length());
        assertThat(brief).doesNotContain("Inclusions");
        InvitationContext first = invite("SHORT", "ENGLISH", false, null);
        InvitationContext second = new InvitationContext(first.kind(), first.name(), first.place(), first.startLocation(), first.type(), first.startDate(), first.endDate(),
                first.days(), first.nights(), first.startTime(), first.pricePerPerson(), first.inclusions(), first.exclusions(), first.meetingPoint(), first.contact(),
                first.registration(), first.style(), first.language(), first.greeting(), false, null, null, null, null, null, 1);
        assertThat(mock.invitation(second).message()).isNotEqualTo(mock.invitation(first).message());
    }

    @Test
    void eventPlanFillsTheDurationAndSplitsTheBudget() {
        EventPlan plan = mock.event(new EventContext("Satsang", "SPIRITUAL_GATHERING", "2027-02-01", "17:00", "Community Hall", 150, 4, 100000, null));
        assertThat(plan.schedule().get(0).title()).isEqualTo("Registration");
        assertThat(plan.schedule().get(0).startTime()).isEqualTo("17:00");
        assertThat(plan.schedule().get(plan.schedule().size() - 1).title()).isEqualTo("Closing ceremony");
        assertThat(plan.schedule().stream().mapToInt(ScheduleEntry::durationMinutes).sum()).isEqualTo(240);
        assertThat(plan.budget().stream().mapToDouble(ExpenseLine::unitAmount).sum()).isEqualTo(100000);
        assertThat(plan.checklist()).extracting(ChecklistEntry::category).contains("Venue", "Invitations", "Guests", "Vendors", "Stage", "Food", "Volunteers");
    }

    /** A planner that returns unusable output, to prove nothing unvalidated gets through the gateway. */
    private static class BrokenPlanner extends MockPlannerAi {
        final AtomicInteger calls = new AtomicInteger();

        @Override
        public ItineraryPlan itinerary(TripContext c) {
            calls.incrementAndGet();
            return new ItineraryPlan(List.of(new DayPlan(1, "Only one day", "X", List.of(), "", "", "")), List.of());
        }

        @Override
        public BudgetEstimate budget(TripContext c) {
            calls.incrementAndGet();
            return new BudgetEstimate(List.of(new ExpenseLine("BRIBES", "nope", "FIXED", -5, "")), List.of());
        }
    }

    @Test
    void invalidAiOutputIsRejectedAndLiveModeRetriesOnce() {
        BrokenPlanner broken = new BrokenPlanner();
        PlannerAi planner = broken;
        AiGateway live = new AiGateway(planner, validator, new AiStatus("LIVE", "test", "test-model", ""));
        assertThatThrownBy(() -> live.itinerary(vrindavan())).isInstanceOf(AiException.class).hasMessageContaining("expected 2");
        assertThat(broken.calls.get()).isEqualTo(2);
        assertThatThrownBy(() -> live.budget(vrindavan())).isInstanceOf(AiException.class).hasMessageContaining("unknown expense category");

        BrokenPlanner again = new BrokenPlanner();
        AiGateway mockMode = new AiGateway(again, validator, new AiStatus("MOCK", "mock", null, ""));
        assertThatThrownBy(() -> mockMode.itinerary(vrindavan())).isInstanceOf(AiException.class);
        assertThat(again.calls.get()).isEqualTo(1);
    }
}
