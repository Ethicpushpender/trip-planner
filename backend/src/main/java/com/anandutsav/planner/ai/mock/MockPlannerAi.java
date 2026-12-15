package com.anandutsav.planner.ai.mock;

import com.anandutsav.planner.ai.PlannerAi;
import com.anandutsav.planner.ai.model.AiModels.*;
import java.util.ArrayList;
import java.util.List;

/**
 * MOCK DEVELOPMENT MODE planner, used when no LLM credentials are configured.
 *
 * It is a rule-based generator, not canned responses: every output is computed from the request
 * (dates, group mix, pace, distance, budget tier). It has no knowledge of any destination, so it never
 * names attractions, timings or vendors; those slots are left for the organizer and flagged for confirmation.
 * Cost figures come from the planning heuristics in {@link Rates} and are always labelled as estimates.
 */
public class MockPlannerAi implements PlannerAi {
    static final String TAG = "[Mock mode] ";

    /** Rough planning heuristics in INR. Not vendor prices; documented in docs/AI.md. */
    static final class Rates {
        static int tier(String t) { return "BUDGET".equals(t) ? 0 : "PREMIUM".equals(t) ? 2 : 1; }
        static final double[] FOOD_PER_PERSON_DAY = {350, 600, 1100};
        static final double[] LOCAL_PER_PERSON_DAY = {100, 150, 300};
        static final double[] ACTIVITY_PER_PERSON_DAY = {100, 200, 400};
        static final double[] GUIDE_PER_DAY = {1500, 2500, 4000};
        static final double[] VEHICLE_TIER_FACTOR = {1.0, 1.15, 1.4};
        static final double DRIVER_ALLOWANCE_PER_DAY = 500;
        static final double AVG_GROUP_SPEED_KMH = 45;

        static double roomRate(String stayType) {
            return switch (stayType) {
                case "BUDGET_HOTEL" -> 1500;
                case "PREMIUM_HOTEL" -> 6500;
                case "ASHRAM_DHARAMSHALA" -> 800;
                case "RESORT" -> 8000;
                default -> 3000;
            };
        }
        static int sharing(String stayType) {
            return switch (stayType) {
                case "BUDGET_HOTEL" -> 3;
                case "ASHRAM_DHARAMSHALA" -> 4;
                default -> 2;
            };
        }
    }

    record Vehicle(String mode, String label, int seats, double perKm, String luggage, String convenience) {}

    static final List<Vehicle> VEHICLES = List.of(
            new Vehicle("BUS", "Bus (45-seater)", 45, 60, "Under-floor luggage hold; comfortably takes one bag per person.", "Whole group travels together; needs wide roads and bus parking near stops."),
            new Vehicle("TEMPO_TRAVELLER", "Tempo traveller (17-seater)", 17, 30, "Rear boot and roof carrier; ask for a carrier if everyone has a bag.", "Easier in narrow lanes and old-town areas; the group is split across vehicles."),
            new Vehicle("PRIVATE_CAR", "Private car / SUV (6-seater)", 6, 18, "Limited boot space; soft bags work better than suitcases.", "Most flexible for small groups; many vehicles to coordinate for a large one."),
            new Vehicle("SELF_DRIVE", "Self-drive car (4 per car)", 4, 10, "Boot space of the participants' own cars.", "Fuel and toll only; relies on participants driving and staying in convoy."));

    private static String label(String enumName) {
        if (enumName == null) return "";
        String s = enumName.replace('_', ' ').toLowerCase();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    static int oneWayMinutes(TripContext c) {
        if (c.driveMinutes() != null && c.driveMinutes() > 0) return (int) Math.round(c.driveMinutes() * 1.25);
        if (c.distanceKm() != null && c.distanceKm() > 0) return (int) Math.round(c.distanceKm() / Rates.AVG_GROUP_SPEED_KMH * 60);
        return -1;
    }

    static String durationText(int minutes) {
        int h = minutes / 60, m = minutes % 60;
        return h == 0 ? m + " min" : m == 0 ? h + " h" : h + " h " + m + " min";
    }

    static String journeyText(TripContext c) {
        int min = oneWayMinutes(c);
        if (min < 0) return "Not estimated: add the one-way distance in trip details";
        if (c.driveMinutes() != null && c.driveMinutes() > 0)
            return "About " + durationText(min) + " one way (driving time from " + c.distanceSource() + " plus 25% for group halts)";
        return "About " + durationText(min) + " one way (estimate: " + Math.round(c.distanceKm()) + " km at ~45 km/h including halts)";
    }

    // ------------------------------------------------------------------ analysis

    @Override
    public TripAnalysis analyze(TripContext c) {
        List<String> assumptions = new ArrayList<>(), warnings = new ArrayList<>(), confirm = new ArrayList<>();
        int travel = oneWayMinutes(c);
        String feasibility = "FEASIBLE";

        assumptions.add("The group travels together from " + c.startLocation() + " and returns there.");
        assumptions.add("Cost figures use built-in planning heuristics for the " + label(c.budgetTier()) + " tier, not vendor prices.");
        if (travel < 0) {
            warnings.add("Distance between " + c.startLocation() + " and " + c.destination() + " is not known, so travel time and transport cost could not be estimated.");
            feasibility = "NEEDS_REVIEW";
        } else {
            if (c.days() == 1 && travel > 240) {
                warnings.add("A one-way journey of about " + durationText(travel) + " leaves very little time at the destination on a one-day trip.");
                feasibility = "NEEDS_REVIEW";
            } else if (travel > 480) {
                warnings.add("The one-way road journey is about " + durationText(travel) + "; consider an overnight train or a halt on the way.");
                feasibility = "TIGHT";
            }
        }
        double perPersonPerDay = c.perPersonBudget() > 0 ? c.perPersonBudget() / c.days() : c.participants() > 0 ? c.totalBudget() / c.participants() / c.days() : 0;
        if (perPersonPerDay <= 0) {
            warnings.add("No budget was entered, so the plan cannot be checked against one.");
        } else if (perPersonPerDay < 700) {
            warnings.add("The budget works out to about Rs. " + Math.round(perPersonPerDay) + " per person per day, which is tight once transport, stay and food are included.");
            if (!"NEEDS_REVIEW".equals(feasibility)) feasibility = "TIGHT";
        }
        if (c.seniors() > 0 || c.has("ELDERLY_FRIENDLY")) warnings.add("Seniors in the group: keep walking distances short, add rest breaks and ask for ground-floor or lift-access rooms.");
        if (c.children() > 0 || c.has("CHILD_FRIENDLY")) warnings.add("Children in the group: plan snack and toilet halts every two hours and avoid late-night arrivals.");
        if (c.has("WHEELCHAIR_ACCESSIBLE")) warnings.add("Wheelchair access must be confirmed for the vehicle, the stay and each place visited.");
        if (c.participants() >= 40) warnings.add("A group of " + c.participants() + " needs volunteers for headcounts and more time at every stop.");

        confirm.add("Opening days and timings of every place you add to the itinerary.");
        confirm.add("Vehicle availability and a written quotation from the transport vendor.");
        if (c.nights() > 0 && !"NONE".equals(c.accommodationType())) confirm.add("Room availability, check-in and check-out times and the final room tariff.");
        if (c.spiritual()) confirm.add("Darshan and aarti timings, dress code and any special-entry passes at the temples.");
        confirm.add("Weather forecast for " + c.destination() + " a few days before departure.");

        String summary = TAG + c.days() + "-day " + label(c.tripType()).toLowerCase() + " for " + c.participants() + " people from "
                + c.startLocation() + " to " + c.destination() + " at a " + label(c.pace()).toLowerCase() + " pace. "
                + "This plan is a structural template: choose the actual places to visit and confirm all timings.";
        return new TripAnalysis(summary, feasibility, assumptions, warnings, confirm);
    }

    // ------------------------------------------------------------------ itinerary

    /** Minute-of-day clock that appends activities in order. */
    private static final class Schedule {
        final List<ActivityPlan> items = new ArrayList<>();
        int t;
        Schedule(int startMinute) { t = startMinute; }

        void at(int minute) { if (minute > t) t = minute; }

        void add(int minutes, String title, String description, String type, String travel, String confirmNote) {
            int m = ((t % 1440) + 1440) % 1440;
            String tod = m < 12 * 60 ? "MORNING" : m < 17 * 60 ? "AFTERNOON" : "EVENING";
            String time = String.format("%02d:%02d", m / 60, m % 60) + (t >= 1440 ? " (+1 day)" : "");
            items.add(new ActivityPlan(tod, time, minutes, title, description, type, travel == null ? "" : travel, confirmNote != null, confirmNote == null ? "" : confirmNote));
            t += minutes;
        }
    }

    @Override
    public ItineraryPlan itinerary(TripContext c) {
        int travel = oneWayMinutes(c);
        boolean travelKnown = travel > 0;
        int journey = travelKnown ? travel : 180;
        String journeyNote = travelKnown ? null : "Travel time is a placeholder. Add the one-way distance in trip details, then regenerate.";
        boolean gentle = c.gentle();
        boolean stay = c.nights() > 0 && !"NONE".equals(c.accommodationType());
        int maxSlots = switch (c.pace() == null ? "MODERATE" : c.pace()) {
            case "RELAXED" -> 2;
            case "PACKED" -> 4;
            default -> 3;
        };
        if (gentle && maxSlots > 3) maxSlots = 3;
        String stayLabel = stay ? label(c.accommodationType()) + " (to be shortlisted; see the Stay tab)" : "";
        String meals = label(c.foodPreference()) + " meals. Breakfast, lunch and dinner slots are marked in the schedule; choose group-friendly restaurants or arrange packed meals and confirm seating for " + c.participants() + ".";

        List<DayPlan> days = new ArrayList<>();
        int slotNo = 0;
        for (int d = 1; d <= c.days(); d++) {
            boolean first = d == 1, last = d == c.days();
            Schedule s = new Schedule(first ? ("RELAXED".equals(c.pace()) ? 7 * 60 : 6 * 60) : 7 * 60);
            boolean lunchDone = false;
            int slots = maxSlots;
            String title;

            if (first) {
                title = c.days() == 1 ? "Day trip to " + c.destination() : "Departure and arrival in " + c.destination();
                s.add(30, "Assemble and depart from " + c.startLocation(), "Headcount, luggage loading and departure.", "TRAVEL", null,
                        "Reporting time and pickup point to be fixed with the transport vendor.");
                s.add(journey + 30, "Journey to " + c.destination(), "Includes a 30-minute breakfast halt on the way.", "TRAVEL", journeyText(c), journeyNote);
                if (stay) s.add(gentle ? 60 : 45, "Check-in and freshen up", "Room allocation and a short break.", "CHECK_IN", null,
                        "Check-in time depends on the property; request early check-in or a luggage room.");
                if (journey > 180) slots = Math.max(1, slots - 1);
            } else {
                title = last ? "Last morning in " + c.destination() + " and return" : "Full day in " + c.destination();
                if (c.spiritual()) s.add(60, "Early morning darshan or prayer", "Optional early visit before breakfast.", "VISIT", null,
                        "Morning darshan and aarti timings change by season; confirm locally.");
                s.add(45, "Breakfast", "", "MEAL", null, null);
            }

            // On the last day of a multi-day trip, or on a day trip, leave time for the return journey.
            int returnStart = Math.max(13 * 60, Math.min(17 * 60, 21 * 60 + 30 - journey));
            int dayEnd = last ? returnStart : 17 * 60 + 30;
            if (last && !first) slots = Math.max(1, slots - 1);
            if (last && !first && stay) {
                s.add(30, "Check-out", "Settle bills and load luggage before sightseeing.", "CHECK_OUT", null, "Confirm the check-out time with the property.");
            }

            int used = 0;
            while (used < slots && s.t + 110 <= dayEnd) {
                if (!lunchDone && s.t >= 12 * 60 + 15) {
                    s.add(60, "Lunch", "", "MEAL", null, null);
                    lunchDone = true;
                    if (gentle || "RELAXED".equals(c.pace())) s.add(45, "Rest break", "Time to rest before the next stop.", "REST", null, null);
                    continue;
                }
                slotNo++;
                used++;
                s.add(90, (c.spiritual() ? "Temple or darshan stop " : "Sightseeing stop ") + slotNo + ": choose a place in " + c.destination(),
                        "Replace this with a place from your shortlist. Mock mode has no destination knowledge and does not suggest attractions.",
                        "VISIT", "Allow 20-30 min local transfer",
                        "Opening days, timings and entry rules are not verified.");
                s.t += 20;
            }
            if (!lunchDone && s.t <= 15 * 60) {
                s.at(12 * 60 + 30);
                s.add(60, "Lunch", "", "MEAL", null, null);
                if (!last && (gentle || "RELAXED".equals(c.pace()))) s.add(45, "Rest break", "Time to rest before the evening.", "REST", null, null);
            }

            if (last) {
                s.at(returnStart);
                s.add(journey + (journey > 150 ? 30 : 0), "Return journey to " + c.startLocation(), journey > 150 ? "Includes a tea or dinner halt on the way." : "", "TRAVEL", journeyText(c), journeyNote);
                s.add(15, "Arrive at " + c.startLocation(), "Trip concludes.", "OTHER", null, null);
            } else {
                s.at(18 * 60);
                if (c.spiritual()) s.add(60, "Evening aarti", "Attend the evening aarti at a temple or ghat of your choice.", "ACTIVITY", null, "Aarti timings change by season; confirm locally.");
                else s.add(60, "Free time", "Local market, a walk or group activities.", "ACTIVITY", null, null);
                s.at(20 * 60);
                s.add(60, "Dinner", "", "MEAL", null, null);
                if (stay) s.add(0, "Overnight stay", stayLabel, "REST", null, null);
            }

            List<String> notes = new ArrayList<>();
            notes.add("All times are suggestions for a group of " + c.participants() + ".");
            if (gentle) notes.add("Keep walking distances short and regroup at every stop.");
            if (c.has("WHEELCHAIR_ACCESSIBLE")) notes.add("Check step-free access at each stop.");
            if (c.spiritual()) notes.add("Carry modest clothing for temple visits; footwear is usually left outside.");
            days.add(new DayPlan(d, title, c.destination(), s.items, meals, last ? "" : stayLabel, String.join(" ", notes)));
        }
        return new ItineraryPlan(days, List.of(
                TAG + "This itinerary is a time template built from your dates, pace and group mix. Add real places and confirm every timing.",
                "Connect an LLM provider (LLM_PROVIDER, LLM_API_KEY) for destination-specific suggestions."));
    }

    // ------------------------------------------------------------------ transport

    @Override
    public TransportPlan transport(TripContext c) {
        List<String> modes = c.transportModes() == null ? List.of() : c.transportModes();
        boolean distanceKnown = c.distanceKm() != null && c.distanceKm() > 0;
        double km = distanceKnown ? c.distanceKm() : 0;
        double billableKm = km * 2 + 30.0 * c.days();
        double factor = Rates.VEHICLE_TIER_FACTOR[Rates.tier(c.budgetTier())];
        String duration = journeyText(c);

        record Draft(Vehicle v, int count, double cost, boolean preferred) {}
        List<Draft> drafts = new ArrayList<>();
        for (Vehicle v : VEHICLES) {
            boolean preferred = modes.contains(v.mode());
            // Always compare bus and tempo traveller for groups; cars only when asked for or the group is small.
            boolean relevant = preferred || v.mode().equals("BUS") && c.participants() > 17
                    || v.mode().equals("TEMPO_TRAVELLER") && c.participants() > 6
                    || v.mode().equals("PRIVATE_CAR") && c.participants() <= 6;
            if (!relevant) continue;
            int count = (int) Math.ceil(c.participants() / (double) v.seats());
            double cost = distanceKnown ? Math.round(count * (billableKm * v.perKm() * factor + c.days() * Rates.DRIVER_ALLOWANCE_PER_DAY)) : 0;
            drafts.add(new Draft(v, count, cost, preferred));
        }
        Draft best = null;
        boolean anyPreferred = drafts.stream().anyMatch(Draft::preferred);
        for (Draft d : drafts) {
            if (anyPreferred && !d.preferred()) continue;
            if (best == null || d.cost() < best.cost() || d.cost() == best.cost() && d.count() < best.count()) best = d;
        }

        List<TransportOption> options = new ArrayList<>();
        for (Draft d : drafts) {
            String basis = distanceKnown
                    ? TAG + "Estimate: " + d.count() + " vehicle(s) x (" + Math.round(billableKm) + " km round trip incl. local running x Rs. "
                            + Math.round(d.v().perKm() * factor) + "/km + Rs. " + Math.round(Rates.DRIVER_ALLOWANCE_PER_DAY) + " driver allowance per day). Tolls, parking and state taxes vary."
                    : TAG + "Not estimated: distance unknown. Enter the distance or a vendor quotation.";
            options.add(new TransportOption(d.v().label(), d.count(), d.v().seats(), km, duration, d.cost(), basis, d.v().luggage(),
                    d.v().convenience() + (c.has("WHEELCHAIR_ACCESSIBLE") ? " Ask the vendor about wheelchair boarding." : ""), d == best));
        }
        if (modes.contains("TRAIN")) {
            double fare = distanceKnown ? Math.round(c.participants() * km * 2 * 1.5 * new double[]{1, 1.8, 3}[Rates.tier(c.budgetTier())]) : 0;
            options.add(new TransportOption("Train", 1, c.participants(), km, "Depends on the train chosen", fare,
                    TAG + (distanceKnown ? "Very rough fare estimate by distance and class; check current fares before quoting." : "Not estimated: distance unknown."),
                    "Luggage travels with passengers; carry what each person can lift.",
                    "Comfortable for long distances; group bookings must be made well in advance and need local transport at both ends.", best == null));
        }
        if (modes.contains("FLIGHT")) {
            options.add(new TransportOption("Flight", 1, c.participants(), km, "Depends on the flight chosen", 0,
                    TAG + "Not estimated: air fares change daily. Enter a live fare or an agent's group quotation.",
                    "Check-in baggage limits apply per passenger.",
                    "Fastest for long distances; needs airport transfers at both ends.", false));
        }
        if (options.isEmpty()) {
            options.add(new TransportOption("Private car / SUV (6-seater)", (int) Math.ceil(c.participants() / 6.0), 6, km, duration, 0,
                    TAG + "Not estimated.", "Limited boot space.", "Flexible for small groups.", true));
        }
        return new TransportPlan(options, List.of(
                "Availability is not checked. Get a written quotation covering tolls, parking, driver allowance and night charges.",
                "Estimates are heuristics, not vendor prices."));
    }

    // ------------------------------------------------------------------ accommodation

    @Override
    public StayPlan accommodation(TripContext c) {
        if (c.nights() <= 0 || "NONE".equals(c.accommodationType())) {
            return new StayPlan(List.of(), List.of("No overnight stay is needed for this trip."));
        }
        List<String> types = new ArrayList<>(List.of(c.accommodationType()));
        String alternative = c.spiritual() ? "ASHRAM_DHARAMSHALA" : "BUDGET_HOTEL";
        if (!types.contains(alternative)) types.add(alternative);

        List<StayOption> options = new ArrayList<>();
        for (String type : types) {
            int sharing = Rates.sharing(type);
            int rooms = (int) Math.ceil(c.participants() / (double) sharing);
            options.add(new StayOption(type, label(type) + " in " + c.destination() + " (to be shortlisted)",
                    "Close to the main places on your itinerary, with parking for the group vehicle.",
                    rooms, sharing + " per room" + (c.children() > 0 ? "; keep families together" : ""),
                    Rates.roomRate(type), c.nights(),
                    c.gentle() ? "Ask for ground-floor or lift-access rooms and western toilets." : "Ask about lift access if any participant needs it.",
                    "Not verified: check the distance to your chosen attractions.", type.equals(c.accommodationType())));
        }
        return new StayPlan(options, List.of(
                TAG + "Room tariffs are planning heuristics by stay type, not quotations from any property.",
                "Confirm availability, check-in and check-out times, extra-bed charges and cancellation terms before collecting advances."));
    }

    // ------------------------------------------------------------------ budget

    @Override
    public BudgetEstimate budget(TripContext c) {
        int tier = Rates.tier(c.budgetTier());
        List<ExpenseLine> lines = new ArrayList<>();

        TransportOption transport = transport(c).options().stream().filter(TransportOption::recommended).findFirst().orElse(null);
        if (transport != null) {
            lines.add(new ExpenseLine("TRANSPORTATION", transport.vehicleType() + " x " + transport.vehiclesRequired() + ", round trip", "FIXED",
                    transport.estimatedCost(), transport.costBasis()));
        }
        StayOption stay = accommodation(c).options().stream().filter(StayOption::recommended).findFirst().orElse(null);
        if (stay != null) {
            lines.add(new ExpenseLine("ACCOMMODATION", stay.roomsRequired() + " rooms x " + stay.nights() + " night(s), " + label(stay.stayType()).toLowerCase(), "FIXED",
                    stay.roomsRequired() * stay.nights() * stay.approxRoomCostPerNight(),
                    TAG + "Heuristic tariff of Rs. " + Math.round(stay.approxRoomCostPerNight()) + " per room per night, " + stay.sharing() + "."));
        }
        lines.add(new ExpenseLine("FOOD", "Breakfast, lunch and dinner", "PER_PERSON_PER_DAY", Rates.FOOD_PER_PERSON_DAY[tier],
                TAG + "Heuristic for three " + label(c.foodPreference()).toLowerCase() + " meals a day at the " + label(c.budgetTier()).toLowerCase() + " tier."));
        lines.add(new ExpenseLine("LOCAL_TRANSPORT", "Local transfers at the destination", "PER_PERSON_PER_DAY", Rates.LOCAL_PER_PERSON_DAY[tier],
                TAG + "Heuristic for autos, e-rickshaws or shuttle runs."));
        lines.add(new ExpenseLine("ACTIVITIES", "Entry fees and activities", "PER_PERSON_PER_DAY", Rates.ACTIVITY_PER_PERSON_DAY[tier],
                TAG + "Placeholder allowance; replace with actual entry fees once places are chosen."));
        lines.add(new ExpenseLine("GUIDE", "Tour guide", "PER_DAY", Rates.GUIDE_PER_DAY[tier], TAG + "Heuristic day rate for one guide."));
        lines.add(new ExpenseLine("MISCELLANEOUS", "Emergency and other costs", "PER_PERSON", 100 + 50 * tier,
                TAG + "Small per-person allowance for water, tips and first aid."));
        return new BudgetEstimate(lines, List.of(
                TAG + "All amounts are rule-of-thumb estimates. Replace them with vendor quotations as you receive them."));
    }

    // ------------------------------------------------------------------ packing

    @Override
    public PackingPlan packing(TripContext c) {
        List<PackingEntry> items = new ArrayList<>();
        String essential = "Essential Items", clothing = "Clothing", spiritual = "Spiritual Trip", group = "Group Travel", special = "Special Requirements";
        for (String s : List.of("Identity proof (original)", "Mobile phone", "Charger", "Power bank", "Wallet with some cash", "Personal medicines", "Water bottle"))
            items.add(new PackingEntry(essential, s, ""));
        items.add(new PackingEntry(clothing, "Daily clothing", c.days() + " set(s), one per day"));
        items.add(new PackingEntry(clothing, "Extra set of clothes", ""));
        items.add(new PackingEntry(clothing, "Comfortable walking footwear", ""));
        items.add(new PackingEntry(clothing, "Weather-appropriate clothing", "Check the forecast for " + c.destination() + " around " + c.departureDate()));
        if (c.nights() > 0) items.add(new PackingEntry(clothing, "Nightwear and toiletries", c.nights() + " night(s)"));
        if (c.spiritual()) {
            for (String s : List.of("Tulsi mala", "Japa beads and bead bag", "Tilak", "Devotional books"))
                items.add(new PackingEntry(spiritual, s, ""));
            items.add(new PackingEntry(spiritual, "Appropriate temple clothing", "Modest attire; confirm any dress code"));
            items.add(new PackingEntry(spiritual, "Bag for footwear", "Footwear is usually left outside temples"));
        }
        if ("ADVENTURE_TRIP".equals(c.tripType()) || c.has("ADVENTURE_ACTIVITIES")) {
            items.add(new PackingEntry(special, "Sturdy shoes with grip", ""));
            items.add(new PackingEntry(special, "Cap, sunscreen and a small daypack", ""));
        }
        for (String s : List.of("First aid kit", "Emergency contact list", "Group ID cards", "Printed itinerary", "Booking confirmations"))
            items.add(new PackingEntry(group, s, "Carried by the organizer"));
        if (c.children() > 0 || c.has("CHILD_FRIENDLY")) items.add(new PackingEntry(special, "Children essentials", "Snacks, spare clothes, any child medicines"));
        if (c.seniors() > 0 || c.has("ELDERLY_FRIENDLY")) items.add(new PackingEntry(special, "Senior citizen medicines", "Regular medicines and prescriptions for the full trip"));
        if (c.has("WHEELCHAIR_ACCESSIBLE")) items.add(new PackingEntry(special, "Accessibility equipment", "Wheelchair, walking stick or other aids"));
        return new PackingPlan(items);
    }

    // ------------------------------------------------------------------ invitation and event

    @Override
    public InvitationText invitation(InvitationContext c) {
        return new InvitationText(MockInvitationWriter.write(c));
    }

    @Override
    public EventPlan event(EventContext c) {
        int total = (int) Math.round(c.durationHours() * 60);
        int start = parseTime(c.startTime(), 10 * 60);
        boolean spiritual = "SPIRITUAL_GATHERING".equals(c.eventType()) || "RELIGIOUS_FESTIVAL".equals(c.eventType());
        boolean formal = "CORPORATE_EVENT".equals(c.eventType()) || "SEMINAR".equals(c.eventType());

        // Fixed blocks, then the remaining time is split around a food break.
        int registration = total >= 180 ? 30 : 15, welcome = 15, opening = total >= 180 ? 30 : 15, closing = total >= 180 ? 30 : 15;
        int food = total >= 240 ? 60 : total >= 120 ? 30 : 15;
        int guest = total >= 180 ? 45 : 0;
        int main = Math.max(15, total - registration - welcome - opening - closing - food - guest);
        int main1 = main / 2 / 5 * 5, main2 = main - main1;

        List<ScheduleEntry> schedule = new ArrayList<>();
        int[] t = {start};
        java.util.function.BiConsumer<Integer, String[]> add = (mins, e) -> {
            if (mins <= 0) return;
            schedule.add(new ScheduleEntry(String.format("%02d:%02d", (t[0] / 60) % 24, t[0] % 60), mins, e[0], e[1], e[2]));
            t[0] += mins;
        };
        add.accept(registration, new String[]{"Registration", "Guests arrive, sign in and are seated.", "REGISTRATION"});
        add.accept(welcome, new String[]{"Welcome", spiritual ? "Welcome address and invocation." : "Welcome address by the host.", "WELCOME"});
        add.accept(opening, new String[]{"Opening session", spiritual ? "Opening kirtan or prayer." : formal ? "Opening remarks and agenda for the day." : "Opening of the programme.", "OPENING"});
        add.accept(main1, new String[]{"Main activities (part 1)", spiritual ? "Discourse, kirtan or the main ritual." : formal ? "Main sessions or workshops." : "Main programme.", "MAIN"});
        add.accept(food, new String[]{total >= 240 ? "Meal break" : "Refreshments", spiritual ? "Prasadam served to all guests." : "Food and refreshments for all guests.", "BREAK"});
        add.accept(guest, new String[]{"Guest session", "Address or session by an invited guest.", "GUEST"});
        add.accept(main2, new String[]{"Main activities (part 2)", "Continuation of the main programme.", "MAIN"});
        add.accept(closing, new String[]{"Closing ceremony", spiritual ? "Closing aarti, thanks and announcements." : "Vote of thanks and closing announcements.", "CLOSING"});

        // Budget: an allocation of the stated budget across categories, not a set of quotations.
        String[][] split = {{"VENUE", "Venue hire", "25"}, {"FOOD", spiritual ? "Prasadam and refreshments" : "Food and refreshments", "35"},
                {"DECORATION", "Decoration", "10"}, {"SOUND_SYSTEM", "Sound system", "7"}, {"PHOTOGRAPHY", "Photography", "6"},
                {"TRANSPORTATION", "Transportation", "5"}, {"GUEST_MANAGEMENT", "Guest management", "5"}, {"MISCELLANEOUS", "Miscellaneous", "7"}};
        List<ExpenseLine> budget = new ArrayList<>();
        for (String[] s : split) {
            double share = Double.parseDouble(s[2]);
            budget.add(new ExpenseLine(s[0], s[1], "FIXED", c.budget() > 0 ? Math.round(c.budget() * share / 100) : 0,
                    TAG + (c.budget() > 0 ? "Suggested allocation of " + s[2] + "% of your budget; replace with vendor quotations." : "No budget entered; fill in a quotation.")));
        }

        List<ChecklistEntry> checklist = new ArrayList<>(List.of(
                new ChecklistEntry("Venue", "Venue booking and written confirmation"),
                new ChecklistEntry("Venue", "Confirm capacity for " + c.attendees() + " attendees, power backup and parking"),
                new ChecklistEntry("Invitations", "Prepare and send invitations"),
                new ChecklistEntry("Guests", "Prepare the guest list and track responses"),
                new ChecklistEntry("Vendors", "Vendor coordination: collect quotations and confirm timings"),
                new ChecklistEntry("Stage", "Stage arrangements: seating, backdrop, lighting and sound check"),
                new ChecklistEntry("Food", "Food arrangements: menu, headcount and serving counters"),
                new ChecklistEntry("Volunteers", "Volunteer assignments for registration, seating and food"),
                new ChecklistEntry("On the day", "Reach the venue early for setup and a run-through")));
        if (spiritual) checklist.add(new ChecklistEntry("Stage", "Altar, puja items and seating for speakers or kirtan leaders"));
        if (formal) checklist.add(new ChecklistEntry("Stage", "Projector, screen, microphones and speaker presentations"));

        return new EventPlan(schedule, budget, checklist, List.of(
                TAG + "Schedule blocks are sized from the event duration; rename them to match your programme.",
                "Confirm sound restrictions, permissions and closing time with the venue."));
    }

    static int parseTime(String hhmm, int fallback) {
        try {
            String[] p = hhmm.trim().split(":");
            return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
