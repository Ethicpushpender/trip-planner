package com.anandutsav.planner.service;

import com.anandutsav.planner.ai.AiGateway;
import com.anandutsav.planner.ai.model.AiModels.*;
import com.anandutsav.planner.common.Errors.AiException;
import com.anandutsav.planner.common.Errors.BadRequestException;
import com.anandutsav.planner.domain.*;
import com.anandutsav.planner.repo.Repositories.EventRepo;
import com.anandutsav.planner.repo.Repositories.TripRepo;
import com.anandutsav.planner.service.TripService.PlanResult;
import com.anandutsav.planner.travel.TravelData.TravelDataProvider;
import com.anandutsav.planner.web.Dtos.InvitationRequest;
import com.anandutsav.planner.web.Dtos.InvitationUpdate;
import jakarta.annotation.PreDestroy;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates AI generation: builds the context, runs the requested AI operations in parallel
 * (outside any database transaction), then hands the validated results to the domain services to store.
 */
@Service
public class PlanningService {
    public enum Section { ANALYSIS, ITINERARY, BUDGET, TRANSPORT, STAY, PACKING }

    private final AiGateway ai;
    private final TripService trips;
    private final EventService events;
    private final AccountService accounts;
    private final TravelDataProvider travel;
    private final TripRepo tripRepo;
    private final EventRepo eventRepo;
    private final ExecutorService pool = Executors.newFixedThreadPool(6, r -> {
        Thread t = new Thread(r, "ai-planner");
        t.setDaemon(true);
        return t;
    });

    public PlanningService(AiGateway ai, TripService trips, EventService events, AccountService accounts, TravelDataProvider travel,
                           TripRepo tripRepo, EventRepo eventRepo) {
        this.ai = ai;
        this.trips = trips;
        this.events = events;
        this.accounts = accounts;
        this.travel = travel;
        this.tripRepo = tripRepo;
        this.eventRepo = eventRepo;
    }

    @PreDestroy
    void shutdown() { pool.shutdownNow(); }

    public static Set<Section> sections(List<String> names) {
        if (names == null || names.isEmpty()) return EnumSet.allOf(Section.class);
        Set<Section> set = EnumSet.noneOf(Section.class);
        for (String n : names) {
            try {
                set.add(Section.valueOf(n.trim().toUpperCase()));
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Unknown section: " + n);
            }
        }
        return set;
    }

    public Trip generateTrip(Long userId, Long tripId, Set<Section> sections) {
        Trip trip = trips.get(userId, tripId);
        if (trip.getDistanceKm() == null) {
            // Real travel data, when a provider is configured; never a guess.
            travel.route(trip.getStartLocation(), trip.getDestination())
                    .ifPresent(r -> trips.setRoute(userId, tripId, r.distanceKm(), r.durationMinutes(), r.source()));
            trip = trips.get(userId, tripId);
        }
        TripContext ctx = trips.context(trip);

        var analysis = async(sections.contains(Section.ANALYSIS), () -> ai.analyze(ctx));
        var itinerary = async(sections.contains(Section.ITINERARY), () -> ai.itinerary(ctx));
        var budget = async(sections.contains(Section.BUDGET), () -> ai.budget(ctx));
        var transport = async(sections.contains(Section.TRANSPORT), () -> ai.transport(ctx));
        var stay = async(sections.contains(Section.STAY), () -> ai.accommodation(ctx));
        var packing = async(sections.contains(Section.PACKING), () -> ai.packing(ctx));

        PlanResult result;
        try {
            result = new PlanResult(analysis.join(), itinerary.join(), budget.join(), transport.join(), stay.join(), packing.join());
        } catch (CompletionException e) {
            if (e.getCause() instanceof AiException ai) throw ai;
            throw new AiException("AI generation failed.", e.getCause());
        }
        return trips.applyPlan(userId, tripId, result, ai.mode());
    }

    private <T> CompletableFuture<T> async(boolean wanted, Supplier<T> call) {
        return wanted ? CompletableFuture.supplyAsync(call, pool) : CompletableFuture.completedFuture(null);
    }

    public Event generateEvent(Long userId, Long eventId) {
        EventPlan plan = ai.event(events.context(events.get(userId, eventId)));
        return events.applyPlan(userId, eventId, plan, ai.mode());
    }

    // ------------------------------------------------------------------ invitations

    @Transactional
    public GeneratedInvitation inviteToTrip(Long userId, Long tripId, InvitationRequest r) {
        Trip t = trips.get(userId, tripId);
        BusinessProfile p = accounts.profile(userId);
        Double price = r.pricePerPerson() != null ? r.pricePerPerson() : t.getPerPersonBudget() != null ? t.getPerPersonBudget().doubleValue() : null;
        String meetingPoint = has(r.meetingPoint()) ? r.meetingPoint() : t.getMeetingPoint();
        InvitationContext ctx = new InvitationContext("TRIP", t.getName(), t.getDestination(), t.getStartLocation(), t.getTripType().name(),
                t.getDepartureDate().toString(), t.getReturnDate().toString(), t.getDurationDays(), t.getNights(), null,
                price, r.inclusions(), r.exclusions(), meetingPoint, contact(r, p), r.registration(),
                r.style().name(), r.language().name(), r.greeting(),
                r.branded(), p.getBusinessName(), p.getTagline(), p.getWebsite(), p.getInstagram(), p.getInvitationFooter(), r.variant());
        GeneratedInvitation inv = newInvitation(r, ai.invitation(ctx).message());
        inv.setTrip(t);
        t.getInvitations().add(0, inv);
        tripRepo.flush();
        return inv;
    }

    @Transactional
    public GeneratedInvitation inviteToEvent(Long userId, Long eventId, InvitationRequest r) {
        Event e = events.get(userId, eventId);
        BusinessProfile p = accounts.profile(userId);
        InvitationContext ctx = new InvitationContext("EVENT", e.getName(), e.getVenue(), null, e.getEventType().name(),
                e.getEventDate().toString(), e.getEventDate().toString(), 1, 0, e.getStartTime(),
                r.pricePerPerson(), r.inclusions(), r.exclusions(), null, contact(r, p), r.registration(),
                r.style().name(), r.language().name(), r.greeting(),
                r.branded(), p.getBusinessName(), p.getTagline(), p.getWebsite(), p.getInstagram(), p.getInvitationFooter(), r.variant());
        GeneratedInvitation inv = newInvitation(r, ai.invitation(ctx).message());
        inv.setEvent(e);
        e.getInvitations().add(0, inv);
        eventRepo.flush();
        return inv;
    }

    /** Contact line: what the organizer typed, else the business profile's own number when branded. Never invented. */
    private static String contact(InvitationRequest r, BusinessProfile p) {
        if (has(r.contact())) return r.contact();
        if (!r.branded()) return null;
        return has(p.getWhatsappNumber()) ? p.getWhatsappNumber() : p.getPhone();
    }

    private GeneratedInvitation newInvitation(InvitationRequest r, String message) {
        GeneratedInvitation inv = new GeneratedInvitation();
        inv.setStyle(r.style());
        inv.setLanguage(r.language());
        inv.setBranded(r.branded());
        inv.setMessage(message);
        inv.setAiMode(ai.mode());
        return inv;
    }

    @Transactional
    public GeneratedInvitation editInvitation(List<GeneratedInvitation> owned, Long id, InvitationUpdate r) {
        GeneratedInvitation inv = TripService.find(owned, id, "Invitation");
        inv.setMessage(r.message());
        inv.setEdited(true);
        return inv;
    }

    private static boolean has(String s) { return s != null && !s.isBlank(); }
}
