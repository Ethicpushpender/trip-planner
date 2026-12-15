package com.anandutsav.planner.service;

import com.anandutsav.planner.ai.model.AiModels.*;
import com.anandutsav.planner.common.Errors.BadRequestException;
import com.anandutsav.planner.common.Errors.NotFoundException;
import com.anandutsav.planner.common.Money;
import com.anandutsav.planner.domain.*;
import com.anandutsav.planner.domain.Enums.*;
import com.anandutsav.planner.repo.Repositories.*;
import com.anandutsav.planner.service.BudgetCalculator.BudgetSummary;
import com.anandutsav.planner.web.Dtos.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Trips and everything stored under a trip except participants. All access is scoped to the owning user. */
@Service
public class TripService {
    private final TripRepo trips;
    private final UserRepo users;
    private final VendorRepo vendors;
    private final AccountService accounts;
    private final BudgetCalculator calculator;

    public TripService(TripRepo trips, UserRepo users, VendorRepo vendors, AccountService accounts, BudgetCalculator calculator) {
        this.trips = trips;
        this.users = users;
        this.vendors = vendors;
        this.accounts = accounts;
        this.calculator = calculator;
    }

    /** What one generation run produced; a null part was not regenerated. */
    public record PlanResult(TripAnalysis analysis, ItineraryPlan itinerary, BudgetEstimate budget, TransportPlan transport,
                             StayPlan stay, PackingPlan packing) {}

    // ------------------------------------------------------------------ trip CRUD

    public Trip get(Long userId, Long tripId) {
        return trips.findByIdAndOwnerId(tripId, userId).orElseThrow(() -> new NotFoundException("Trip"));
    }

    @Transactional(readOnly = true)
    public List<TripSummary> list(Long userId) {
        return trips.findByOwnerIdOrderByDepartureDateDesc(userId).stream().map(this::summary).toList();
    }

    public TripSummary summary(Trip t) {
        BudgetSummary b = budget(t);
        return new TripSummary(t.getId(), t.getName(), t.getDestination(), t.getStartLocation(), t.getTripType(), t.getDepartureDate(),
                t.getReturnDate(), t.getDurationDays(), t.getParticipants(), t.getStatus(), t.getEffectiveBudget(), b.total(), b.actualTotal(),
                t.getParticipantList().size(), t.getGeneratedAt() != null, t.isBranded());
    }

    public BudgetSummary budget(Trip t) {
        return calculator.summarize(t.getExpenses(), t.getParticipants(), t.getDurationDays(), t.getEffectiveBudget(), t.getContingencyPercent(), t.getAdvancePercent());
    }

    @Transactional
    public Trip create(Long userId, TripRequest r) {
        Trip t = new Trip();
        t.setOwner(users.getReferenceById(userId));
        BusinessProfile profile = accounts.profile(userId);
        t.setContingencyPercent(profile.getDefaultContingencyPercent());
        t.setAdvancePercent(profile.getDefaultAdvancePercent());
        apply(t, r);
        return trips.save(t);
    }

    @Transactional
    public Trip update(Long userId, Long tripId, TripRequest r) {
        Trip t = get(userId, tripId);
        apply(t, r);
        // Keep itinerary days aligned with the (possibly changed) dates.
        t.getDays().removeIf(d -> d.getDayNumber() > t.getDurationDays());
        for (TripDay d : t.getDays()) d.setDate(t.getDepartureDate().plusDays(d.getDayNumber() - 1L));
        return t;
    }

    private void apply(Trip t, TripRequest r) {
        if (r.returnDate().isBefore(r.departureDate())) throw new BadRequestException("Return date cannot be before the departure date.");
        if (r.departureDate().plusDays(60).isBefore(r.returnDate())) throw new BadRequestException("Trips longer than 60 days are not supported.");
        if (r.children() + r.seniors() > r.participants()) throw new BadRequestException("Children and senior citizens together cannot exceed the number of participants.");

        boolean routeChanged = !Objects.equals(t.getStartLocation(), r.startLocation().trim()) || !Objects.equals(t.getDestination(), r.destination().trim());
        t.setName(r.name().trim());
        t.setDestination(r.destination().trim());
        t.setStartLocation(r.startLocation().trim());
        t.setTripType(r.tripType());
        t.setDepartureDate(r.departureDate());
        t.setReturnDate(r.returnDate());
        t.setParticipants(r.participants());
        t.setChildren(r.children());
        t.setSeniors(r.seniors());
        t.setTotalBudget(r.totalBudget() != null && r.totalBudget().signum() > 0 ? r.totalBudget() : null);
        t.setPerPersonBudget(r.perPersonBudget() != null && r.perPersonBudget().signum() > 0 ? r.perPersonBudget() : null);
        if (r.budgetTier() != null) t.setBudgetTier(r.budgetTier());
        t.setTransportModes(r.transportModes() == null ? new ArrayList<>() : new ArrayList<>(r.transportModes().stream().map(Enum::name).distinct().toList()));
        if (r.accommodationType() != null) t.setAccommodationType(r.accommodationType());
        if (r.foodPreference() != null) t.setFoodPreference(r.foodPreference());
        if (r.pace() != null) t.setPace(r.pace());
        t.setSpecialRequirements(r.specialRequirements() == null ? new ArrayList<>() : new ArrayList<>(r.specialRequirements().stream().map(Enum::name).distinct().toList()));
        t.setAdditionalInstructions(r.additionalInstructions());
        t.setMeetingPoint(r.meetingPoint() == null || r.meetingPoint().isBlank() ? null : r.meetingPoint().trim());
        if (r.status() != null) t.setStatus(r.status());
        if (r.branded() != null) t.setBranded(r.branded());
        if (r.contingencyPercent() != null) t.setContingencyPercent(r.contingencyPercent());
        if (r.advancePercent() != null) t.setAdvancePercent(r.advancePercent());

        if (r.distanceKm() != null) {
            if (!r.distanceKm().equals(t.getDistanceKm()) || routeChanged) {
                t.setDistanceKm(r.distanceKm());
                t.setDistanceSource("Entered by organizer");
                t.setDriveMinutes(null);
            }
        } else {
            t.setDistanceKm(null);
            t.setDistanceSource(null);
            t.setDriveMinutes(null);
        }
    }

    @Transactional
    public void delete(Long userId, Long tripId) {
        trips.delete(get(userId, tripId));
    }

    /** Copies the plan (itinerary, estimates, options, checklist) but not participants, payments, quotations or invitations. */
    @Transactional
    public Trip duplicate(Long userId, Long tripId) {
        Trip s = get(userId, tripId);
        Trip t = new Trip();
        t.setOwner(s.getOwner());
        t.setName(("Copy of " + s.getName()).substring(0, Math.min(150, s.getName().length() + 8)));
        t.setDestination(s.getDestination());
        t.setStartLocation(s.getStartLocation());
        t.setTripType(s.getTripType());
        t.setDepartureDate(s.getDepartureDate());
        t.setReturnDate(s.getReturnDate());
        t.setParticipants(s.getParticipants());
        t.setChildren(s.getChildren());
        t.setSeniors(s.getSeniors());
        t.setTotalBudget(s.getTotalBudget());
        t.setPerPersonBudget(s.getPerPersonBudget());
        t.setBudgetTier(s.getBudgetTier());
        t.setContingencyPercent(s.getContingencyPercent());
        t.setAdvancePercent(s.getAdvancePercent());
        t.setTransportModes(new ArrayList<>(s.getTransportModes()));
        t.setAccommodationType(s.getAccommodationType());
        t.setFoodPreference(s.getFoodPreference());
        t.setPace(s.getPace());
        t.setSpecialRequirements(new ArrayList<>(s.getSpecialRequirements()));
        t.setAdditionalInstructions(s.getAdditionalInstructions());
        t.setDistanceKm(s.getDistanceKm());
        t.setDistanceSource(s.getDistanceSource());
        t.setDriveMinutes(s.getDriveMinutes());
        t.setMeetingPoint(s.getMeetingPoint());
        t.setBranded(s.isBranded());
        t.setAnalysis(s.getAnalysis());
        t.setAiMode(s.getAiMode());
        t.setGeneratedAt(s.getGeneratedAt());
        t.setStatus(TripStatus.DRAFT);

        for (TripDay sd : s.getDays()) {
            TripDay d = new TripDay();
            d.setTrip(t);
            d.setDayNumber(sd.getDayNumber());
            d.setDate(sd.getDate());
            d.setTitle(sd.getTitle());
            d.setLocation(sd.getLocation());
            d.setMealSuggestions(sd.getMealSuggestions());
            d.setAccommodationSuggestion(sd.getAccommodationSuggestion());
            d.setTravelNotes(sd.getTravelNotes());
            for (ItineraryActivity sa : sd.getActivities()) {
                ItineraryActivity a = new ItineraryActivity();
                a.setDay(d);
                a.setPosition(sa.getPosition());
                a.setTimeOfDay(sa.getTimeOfDay());
                a.setStartTime(sa.getStartTime());
                a.setDurationMinutes(sa.getDurationMinutes());
                a.setTitle(sa.getTitle());
                a.setDescription(sa.getDescription());
                a.setType(sa.getType());
                a.setTravelTimeFromPrevious(sa.getTravelTimeFromPrevious());
                a.setNeedsConfirmation(sa.isNeedsConfirmation());
                a.setConfirmationNote(sa.getConfirmationNote());
                d.getActivities().add(a);
            }
            t.getDays().add(d);
        }
        for (Expense se : s.getExpenses()) {
            Expense e = new Expense();
            e.setTrip(t);
            e.setCategory(se.getCategory());
            e.setDescription(se.getDescription());
            e.setBasis(se.getBasis());
            e.setUnitAmount(se.getUnitAmount());
            e.setSource(se.getSource());
            e.setNotes(se.getNotes());
            t.getExpenses().add(e);
        }
        for (Transportation st : s.getTransports()) {
            Transportation x = new Transportation();
            x.setTrip(t);
            x.setVehicleType(st.getVehicleType());
            x.setVehiclesRequired(st.getVehiclesRequired());
            x.setSeatsPerVehicle(st.getSeatsPerVehicle());
            x.setDistanceKm(st.getDistanceKm());
            x.setEstimatedDuration(st.getEstimatedDuration());
            x.setEstimatedCost(st.getEstimatedCost());
            x.setCostBasis(st.getCostBasis());
            x.setLuggageNote(st.getLuggageNote());
            x.setConvenienceNote(st.getConvenienceNote());
            x.setRecommended(st.isRecommended());
            x.setSource(st.getSource());
            t.getTransports().add(x);
        }
        for (Accommodation sa : s.getAccommodations()) {
            Accommodation a = new Accommodation();
            a.setTrip(t);
            a.setName(sa.getName());
            a.setStayType(sa.getStayType());
            a.setLocationHint(sa.getLocationHint());
            a.setRoomsRequired(sa.getRoomsRequired());
            a.setSharing(sa.getSharing());
            a.setRoomCostPerNight(sa.getRoomCostPerNight());
            a.setNights(sa.getNights());
            a.setAccessibilityNote(sa.getAccessibilityNote());
            a.setDistanceNote(sa.getDistanceNote());
            a.setRecommended(sa.isRecommended());
            a.setSource(sa.getSource());
            t.getAccommodations().add(a);
        }
        for (PackingItem sp : s.getPackingItems()) {
            PackingItem p = new PackingItem();
            p.setTrip(t);
            p.setCategory(sp.getCategory());
            p.setName(sp.getName());
            p.setNote(sp.getNote());
            p.setSource(sp.getSource());
            t.getPackingItems().add(p);
        }
        return trips.save(t);
    }

    // ------------------------------------------------------------------ AI context and plan application

    public TripContext context(Trip t) {
        return new TripContext(t.getName(), t.getDestination(), t.getStartLocation(), t.getTripType().name(),
                t.getDepartureDate().toString(), t.getReturnDate().toString(), t.getDurationDays(), t.getNights(),
                t.getParticipants(), t.getChildren(), t.getSeniors(),
                t.getEffectiveBudget().doubleValue(),
                t.getPerPersonBudget() != null ? t.getPerPersonBudget().doubleValue() : Money.div(t.getEffectiveBudget(), t.getParticipants()).doubleValue(),
                t.getBudgetTier().name(), List.copyOf(t.getTransportModes()), t.getAccommodationType().name(), t.getFoodPreference().name(),
                t.getPace().name(), List.copyOf(t.getSpecialRequirements()), t.getAdditionalInstructions(),
                t.getDistanceKm(), t.getDistanceSource(), t.getDriveMinutes());
    }

    @Transactional
    public void setRoute(Long userId, Long tripId, double km, Integer minutes, String source) {
        Trip t = get(userId, tripId);
        t.setDistanceKm(km);
        t.setDriveMinutes(minutes);
        t.setDistanceSource(source);
    }

    @Transactional
    public Trip applyPlan(Long userId, Long tripId, PlanResult plan, String aiMode) {
        Trip t = get(userId, tripId);
        if (plan.analysis() != null) t.setAnalysis(plan.analysis());

        if (plan.itinerary() != null) {
            t.getDays().clear();
            trips.flush();
            for (DayPlan dp : plan.itinerary().days()) {
                TripDay d = new TripDay();
                d.setTrip(t);
                d.setDayNumber(dp.dayNumber());
                d.setDate(t.getDepartureDate().plusDays(dp.dayNumber() - 1L));
                d.setTitle(cut(dp.title(), 200));
                d.setLocation(cut(dp.location(), 200));
                d.setMealSuggestions(cut(dp.mealSuggestions(), 1000));
                d.setAccommodationSuggestion(cut(dp.accommodationSuggestion(), 1000));
                d.setTravelNotes(cut(dp.travelNotes(), 2000));
                int pos = 0;
                for (ActivityPlan ap : dp.activities()) {
                    ItineraryActivity a = new ItineraryActivity();
                    a.setDay(d);
                    a.setPosition(pos++);
                    a.setTimeOfDay(parse(TimeOfDay.class, ap.timeOfDay(), TimeOfDay.MORNING));
                    a.setStartTime(cut(ap.startTime(), 20));
                    a.setDurationMinutes(ap.durationMinutes());
                    a.setTitle(cut(ap.title(), 200));
                    a.setDescription(cut(ap.description(), 1500));
                    a.setType(parse(ActivityType.class, ap.type(), ActivityType.ACTIVITY));
                    a.setTravelTimeFromPrevious(cut(ap.travelTimeFromPrevious(), 200));
                    a.setNeedsConfirmation(ap.needsConfirmation());
                    a.setConfirmationNote(cut(ap.confirmationNote(), 500));
                    d.getActivities().add(a);
                }
                t.getDays().add(d);
            }
        }

        if (plan.budget() != null) {
            // Only untouched AI estimates are replaced; quotations, actuals and manual lines are the organizer's data.
            t.getExpenses().removeIf(e -> e.getSource() == Source.AI && e.getStatus() == CostStatus.ESTIMATE && e.getQuotedAmount() == null && e.getActualAmount() == null);
            for (ExpenseLine l : plan.budget().lines()) {
                Expense e = new Expense();
                e.setTrip(t);
                e.setCategory(parse(ExpenseCategory.class, l.category(), ExpenseCategory.MISCELLANEOUS));
                e.setDescription(cut(l.description(), 300));
                e.setBasis(parse(CostBasis.class, l.basis(), CostBasis.FIXED));
                e.setUnitAmount(Money.of(l.unitAmount()));
                e.setSource(Source.AI);
                e.setNotes(cut(l.rationale(), 1000));
                t.getExpenses().add(e);
            }
        }

        if (plan.transport() != null) {
            t.getTransports().removeIf(x -> x.getSource() == Source.AI && !x.isSelected() && x.getStatus() == CostStatus.ESTIMATE && x.getQuotedCost() == null);
            for (TransportOption o : plan.transport().options()) {
                Transportation x = new Transportation();
                x.setTrip(t);
                x.setVehicleType(cut(o.vehicleType(), 80));
                x.setVehiclesRequired(o.vehiclesRequired());
                x.setSeatsPerVehicle(o.seatsPerVehicle());
                x.setDistanceKm(o.approxDistanceKm() > 0 ? o.approxDistanceKm() : null);
                x.setEstimatedDuration(cut(o.estimatedDuration(), 200));
                x.setEstimatedCost(o.estimatedCost() > 0 ? Money.of(o.estimatedCost()) : null);
                x.setCostBasis(cut(o.costBasis(), 500));
                x.setLuggageNote(cut(o.luggageNote(), 500));
                x.setConvenienceNote(cut(o.convenienceNote(), 500));
                x.setRecommended(o.recommended());
                x.setSource(Source.AI);
                t.getTransports().add(x);
            }
        }

        if (plan.stay() != null) {
            t.getAccommodations().removeIf(a -> a.getSource() == Source.AI && !a.isSelected() && a.getStatus() == CostStatus.ESTIMATE && a.getQuotedCost() == null);
            for (StayOption o : plan.stay().options()) {
                Accommodation a = new Accommodation();
                a.setTrip(t);
                a.setName(cut(o.name(), 150));
                a.setStayType(cut(o.stayType(), 40));
                a.setLocationHint(cut(o.locationHint(), 300));
                a.setRoomsRequired(o.roomsRequired());
                a.setSharing(cut(o.sharing(), 100));
                a.setRoomCostPerNight(o.approxRoomCostPerNight() > 0 ? Money.of(o.approxRoomCostPerNight()) : null);
                a.setNights(o.nights() > 0 ? o.nights() : t.getNights());
                a.setAccessibilityNote(cut(o.accessibilityNote(), 500));
                a.setDistanceNote(cut(o.distanceNote(), 500));
                a.setRecommended(o.recommended());
                a.setSource(Source.AI);
                t.getAccommodations().add(a);
            }
        }

        if (plan.packing() != null) {
            // Keep the organizer's own items and anything already ticked off.
            t.getPackingItems().removeIf(p -> p.getSource() == Source.AI && !p.isPacked());
            Set<String> existing = new HashSet<>();
            for (PackingItem p : t.getPackingItems()) existing.add(p.getName().trim().toLowerCase());
            for (PackingEntry entry : plan.packing().items()) {
                if (!existing.add(entry.name().trim().toLowerCase())) continue;
                PackingItem p = new PackingItem();
                p.setTrip(t);
                p.setCategory(cut(entry.category(), 60));
                p.setName(cut(entry.name(), 200));
                p.setNote(cut(entry.note(), 300));
                p.setSource(Source.AI);
                t.getPackingItems().add(p);
            }
        }

        t.setAiMode(aiMode);
        t.setGeneratedAt(Instant.now());
        if (t.getStatus() == TripStatus.DRAFT) t.setStatus(TripStatus.PLANNED);
        trips.flush();
        return t;
    }

    // ------------------------------------------------------------------ itinerary editing

    @Transactional
    public Trip replaceItinerary(Long userId, Long tripId, ItineraryRequest r) {
        Trip t = get(userId, tripId);
        if (r.days().size() > t.getDurationDays()) throw new BadRequestException("The itinerary has more days than the trip.");
        t.getDays().clear();
        trips.flush();
        int n = 0;
        for (DayRequest dr : r.days()) {
            TripDay d = new TripDay();
            d.setTrip(t);
            d.setDayNumber(++n);
            d.setDate(t.getDepartureDate().plusDays(n - 1L));
            d.setTitle(dr.title());
            d.setLocation(dr.location());
            d.setMealSuggestions(dr.mealSuggestions());
            d.setAccommodationSuggestion(dr.accommodationSuggestion());
            d.setTravelNotes(dr.travelNotes());
            int pos = 0;
            for (ActivityRequest ar : dr.activities()) {
                ItineraryActivity a = new ItineraryActivity();
                a.setDay(d);
                a.setPosition(pos++);
                a.setTimeOfDay(ar.timeOfDay());
                a.setStartTime(ar.startTime());
                a.setDurationMinutes(ar.durationMinutes());
                a.setTitle(ar.title().trim());
                a.setDescription(ar.description());
                a.setType(ar.type() == null ? ActivityType.ACTIVITY : ar.type());
                a.setTravelTimeFromPrevious(ar.travelTimeFromPrevious());
                a.setNeedsConfirmation(ar.needsConfirmation());
                a.setConfirmationNote(ar.confirmationNote());
                d.getActivities().add(a);
            }
            t.getDays().add(d);
        }
        trips.flush();
        return t;
    }

    // ------------------------------------------------------------------ expenses

    @Transactional
    public BudgetSummary addExpense(Long userId, Long tripId, ExpenseRequest r) {
        Trip t = get(userId, tripId);
        Expense e = new Expense();
        e.setTrip(t);
        applyExpense(e, r, vendor(userId, r.vendorId()));
        t.getExpenses().add(e);
        trips.flush();
        return budget(t);
    }

    @Transactional
    public BudgetSummary updateExpense(Long userId, Long tripId, Long expenseId, ExpenseRequest r) {
        Trip t = get(userId, tripId);
        applyExpense(find(t.getExpenses(), expenseId, "Expense"), r, vendor(userId, r.vendorId()));
        return budget(t);
    }

    @Transactional
    public BudgetSummary deleteExpense(Long userId, Long tripId, Long expenseId) {
        Trip t = get(userId, tripId);
        t.getExpenses().remove(find(t.getExpenses(), expenseId, "Expense"));
        return budget(t);
    }

    Vendor vendor(Long userId, Long vendorId) {
        return vendorId == null ? null : vendors.findByIdAndOwnerId(vendorId, userId).orElseThrow(() -> new NotFoundException("Vendor"));
    }

    static void applyExpense(Expense e, ExpenseRequest r, Vendor vendor) {
        e.setCategory(r.category());
        e.setDescription(r.description().trim());
        e.setBasis(r.basis());
        e.setUnitAmount(Money.round(r.unitAmount()));
        e.setQuotedAmount(r.quotedAmount());
        e.setActualAmount(r.actualAmount());
        CostStatus status = r.status() == null ? CostStatus.ESTIMATE : r.status();
        // A line with a quotation is no longer just an estimate; a line without one cannot be "quoted".
        if (r.quotedAmount() != null && status == CostStatus.ESTIMATE) status = CostStatus.QUOTED;
        if (r.quotedAmount() == null && status == CostStatus.QUOTED) status = CostStatus.ESTIMATE;
        e.setStatus(status);
        e.setVendor(vendor);
        e.setNotes(r.notes());
    }

    // ------------------------------------------------------------------ transport, stay, packing

    @Transactional
    public Transportation saveTransport(Long userId, Long tripId, Long id, TransportRequest r) {
        Trip t = get(userId, tripId);
        Transportation x = id == null ? new Transportation() : find(t.getTransports(), id, "Transport option");
        if (id == null) {
            x.setTrip(t);
            t.getTransports().add(x);
        }
        x.setVehicleType(r.vehicleType().trim());
        x.setVehiclesRequired(r.vehiclesRequired());
        x.setSeatsPerVehicle(r.seatsPerVehicle());
        x.setDistanceKm(r.distanceKm());
        x.setEstimatedDuration(r.estimatedDuration());
        x.setEstimatedCost(r.estimatedCost());
        x.setCostBasis(r.costBasis());
        x.setLuggageNote(r.luggageNote());
        x.setConvenienceNote(r.convenienceNote());
        x.setVendorName(r.vendorName());
        x.setVendorContact(r.vendorContact());
        x.setQuotedCost(r.quotedCost());
        x.setStatus(status(r.status(), r.quotedCost()));
        if (r.selected()) for (Transportation other : t.getTransports()) other.setSelected(false);
        x.setSelected(r.selected());
        trips.flush();
        return x;
    }

    @Transactional
    public void deleteTransport(Long userId, Long tripId, Long id) {
        Trip t = get(userId, tripId);
        t.getTransports().remove(find(t.getTransports(), id, "Transport option"));
    }

    @Transactional
    public Accommodation saveStay(Long userId, Long tripId, Long id, StayRequest r) {
        Trip t = get(userId, tripId);
        Accommodation a = id == null ? new Accommodation() : find(t.getAccommodations(), id, "Accommodation");
        if (id == null) {
            a.setTrip(t);
            t.getAccommodations().add(a);
        }
        a.setName(r.name().trim());
        a.setStayType(r.stayType());
        a.setLocationHint(r.locationHint());
        a.setRoomsRequired(r.roomsRequired());
        a.setSharing(r.sharing());
        a.setRoomCostPerNight(r.roomCostPerNight());
        a.setNights(r.nights());
        a.setAccessibilityNote(r.accessibilityNote());
        a.setDistanceNote(r.distanceNote());
        a.setVendorName(r.vendorName());
        a.setVendorContact(r.vendorContact());
        a.setQuotedCost(r.quotedCost());
        a.setStatus(status(r.status(), r.quotedCost()));
        if (r.selected()) for (Accommodation other : t.getAccommodations()) other.setSelected(false);
        a.setSelected(r.selected());
        trips.flush();
        return a;
    }

    @Transactional
    public void deleteStay(Long userId, Long tripId, Long id) {
        Trip t = get(userId, tripId);
        t.getAccommodations().remove(find(t.getAccommodations(), id, "Accommodation"));
    }

    private static CostStatus status(CostStatus requested, BigDecimal quoted) {
        CostStatus s = requested == null ? CostStatus.ESTIMATE : requested;
        if (quoted != null && s == CostStatus.ESTIMATE) return CostStatus.QUOTED;
        if (quoted == null && s == CostStatus.QUOTED) return CostStatus.ESTIMATE;
        return s;
    }

    @Transactional
    public PackingItem savePacking(Long userId, Long tripId, Long id, PackingRequest r) {
        Trip t = get(userId, tripId);
        PackingItem p = id == null ? new PackingItem() : find(t.getPackingItems(), id, "Packing item");
        if (id == null) {
            p.setTrip(t);
            t.getPackingItems().add(p);
        }
        p.setCategory(r.category().trim());
        p.setName(r.name().trim());
        p.setNote(r.note());
        p.setPacked(r.packed());
        trips.flush();
        return p;
    }

    @Transactional
    public void deletePacking(Long userId, Long tripId, Long id) {
        Trip t = get(userId, tripId);
        t.getPackingItems().remove(find(t.getPackingItems(), id, "Packing item"));
    }

    // ------------------------------------------------------------------ helpers

    static <T extends BaseEntity> T find(List<T> list, Long id, String what) {
        return list.stream().filter(x -> Objects.equals(x.getId(), id)).findFirst().orElseThrow(() -> new NotFoundException(what));
    }

    static String cut(String s, int max) {
        if (s == null) return null;
        s = s.trim();
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    static <E extends Enum<E>> E parse(Class<E> type, String value, E fallback) {
        if (value == null) return fallback;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    static LocalDate today() { return LocalDate.now(); }
}
