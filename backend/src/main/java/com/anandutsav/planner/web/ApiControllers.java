package com.anandutsav.planner.web;

import com.anandutsav.planner.ai.AiGateway;
import com.anandutsav.planner.ai.model.AiModels.AiStatus;
import com.anandutsav.planner.common.Errors.NotFoundException;
import com.anandutsav.planner.config.SecurityConfig.AuthUser;
import com.anandutsav.planner.domain.*;
import com.anandutsav.planner.repo.Repositories.ExpenseRepo;
import com.anandutsav.planner.repo.Repositories.VendorRepo;
import com.anandutsav.planner.repo.Repositories.UserRepo;
import com.anandutsav.planner.service.*;
import com.anandutsav.planner.service.BudgetCalculator.BudgetSummary;
import com.anandutsav.planner.web.Dtos.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** REST API. Every handler takes the authenticated user and passes its id down, so all data access is owner-scoped. */
public final class ApiControllers {
    private ApiControllers() {}

    public record ParticipantsResponse(List<Participant> participants, ParticipantStats stats) {}

    @RestController
    @RequestMapping("/api")
    public static class MetaController {
        private final AccountService accounts;
        private final AiGateway ai;
        private final DashboardService dashboards;
        private final JsonNode templates;

        public MetaController(AccountService accounts, AiGateway ai, DashboardService dashboards, ObjectMapper mapper) throws IOException {
            this.accounts = accounts;
            this.ai = ai;
            this.dashboards = dashboards;
            try (var in = new ClassPathResource("templates.json").getInputStream()) {
                this.templates = mapper.readTree(in);
            }
        }

        @GetMapping("/health")
        public Map<String, String> health() { return Map.of("status", "ok"); }

        @PostMapping("/auth/register") @ResponseStatus(HttpStatus.CREATED)
        public AuthResponse register(@Valid @RequestBody RegisterRequest r) { return accounts.register(r); }

        @PostMapping("/auth/login")
        public AuthResponse login(@Valid @RequestBody LoginRequest r) { return accounts.login(r); }

        @GetMapping("/auth/me")
        public UserInfo me(@AuthenticationPrincipal AuthUser u) { return accounts.me(u.id()); }

        @GetMapping("/ai/status")
        public AiStatus aiStatus() { return ai.status(); }

        @GetMapping("/templates")
        public JsonNode templates() { return templates; }

        @GetMapping("/dashboard")
        public Dashboard dashboard(@AuthenticationPrincipal AuthUser u) { return dashboards.dashboard(u.id()); }

        @GetMapping("/profile")
        public BusinessProfile profile(@AuthenticationPrincipal AuthUser u) { return accounts.profile(u.id()); }

        @PutMapping("/profile")
        public BusinessProfile updateProfile(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody ProfileRequest r) { return accounts.updateProfile(u.id(), r); }

        @PostMapping("/profile/reset")
        public BusinessProfile resetProfile(@AuthenticationPrincipal AuthUser u) { return accounts.resetProfile(u.id()); }
    }

    @RestController
    @RequestMapping("/api/trips")
    public static class TripController {
        private final TripService trips;
        private final PlanningService planning;
        private final ParticipantService participants;

        public TripController(TripService trips, PlanningService planning, ParticipantService participants) {
            this.trips = trips;
            this.planning = planning;
            this.participants = participants;
        }

        @GetMapping
        public List<TripSummary> list(@AuthenticationPrincipal AuthUser u) { return trips.list(u.id()); }

        @PostMapping @ResponseStatus(HttpStatus.CREATED)
        public Trip create(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody TripRequest r) { return trips.create(u.id(), r); }

        @GetMapping("/{id}")
        public Trip get(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) { return trips.get(u.id(), id); }

        @PutMapping("/{id}")
        public Trip update(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody TripRequest r) { return trips.update(u.id(), id, r); }

        @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
        public void delete(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) { trips.delete(u.id(), id); }

        @PostMapping("/{id}/duplicate") @ResponseStatus(HttpStatus.CREATED)
        public Trip duplicate(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) { return trips.duplicate(u.id(), id); }

        /** Runs the AI operations. Body is optional: {"sections": ["ITINERARY", ...]}; default is all sections. */
        @PostMapping("/{id}/generate")
        public Trip generate(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @RequestBody(required = false) GenerateRequest r) {
            return planning.generateTrip(u.id(), id, PlanningService.sections(r == null ? null : r.sections()));
        }

        @GetMapping("/{id}/budget")
        public BudgetSummary budget(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) { return trips.budget(trips.get(u.id(), id)); }

        @PutMapping("/{id}/itinerary")
        public Trip itinerary(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody ItineraryRequest r) { return trips.replaceItinerary(u.id(), id, r); }

        @PostMapping("/{id}/expenses")
        public BudgetSummary addExpense(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody ExpenseRequest r) { return trips.addExpense(u.id(), id, r); }

        @PutMapping("/{id}/expenses/{expenseId}")
        public BudgetSummary updateExpense(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long expenseId, @Valid @RequestBody ExpenseRequest r) {
            return trips.updateExpense(u.id(), id, expenseId, r);
        }

        @DeleteMapping("/{id}/expenses/{expenseId}")
        public BudgetSummary deleteExpense(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long expenseId) { return trips.deleteExpense(u.id(), id, expenseId); }

        @PostMapping("/{id}/transport")
        public Transportation addTransport(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody TransportRequest r) { return trips.saveTransport(u.id(), id, null, r); }

        @PutMapping("/{id}/transport/{itemId}")
        public Transportation updateTransport(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long itemId, @Valid @RequestBody TransportRequest r) {
            return trips.saveTransport(u.id(), id, itemId, r);
        }

        @DeleteMapping("/{id}/transport/{itemId}") @ResponseStatus(HttpStatus.NO_CONTENT)
        public void deleteTransport(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long itemId) { trips.deleteTransport(u.id(), id, itemId); }

        @PostMapping("/{id}/stays")
        public Accommodation addStay(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody StayRequest r) { return trips.saveStay(u.id(), id, null, r); }

        @PutMapping("/{id}/stays/{itemId}")
        public Accommodation updateStay(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long itemId, @Valid @RequestBody StayRequest r) {
            return trips.saveStay(u.id(), id, itemId, r);
        }

        @DeleteMapping("/{id}/stays/{itemId}") @ResponseStatus(HttpStatus.NO_CONTENT)
        public void deleteStay(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long itemId) { trips.deleteStay(u.id(), id, itemId); }

        @PostMapping("/{id}/packing")
        public PackingItem addPacking(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody PackingRequest r) { return trips.savePacking(u.id(), id, null, r); }

        @PutMapping("/{id}/packing/{itemId}")
        public PackingItem updatePacking(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long itemId, @Valid @RequestBody PackingRequest r) {
            return trips.savePacking(u.id(), id, itemId, r);
        }

        @DeleteMapping("/{id}/packing/{itemId}") @ResponseStatus(HttpStatus.NO_CONTENT)
        public void deletePacking(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long itemId) { trips.deletePacking(u.id(), id, itemId); }

        // ---- participants and payments

        @GetMapping("/{id}/participants")
        public ParticipantsResponse participants(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) {
            List<Participant> list = trips.get(u.id(), id).getParticipantList();
            return new ParticipantsResponse(list, participants.stats(list));
        }

        @PostMapping("/{id}/participants") @ResponseStatus(HttpStatus.CREATED)
        public Participant addParticipant(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody ParticipantRequest r) { return participants.add(u.id(), id, r); }

        @PutMapping("/{id}/participants/{participantId}")
        public Participant updateParticipant(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long participantId, @Valid @RequestBody ParticipantRequest r) {
            return participants.update(u.id(), id, participantId, r);
        }

        @DeleteMapping("/{id}/participants/{participantId}") @ResponseStatus(HttpStatus.NO_CONTENT)
        public void deleteParticipant(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long participantId) { participants.delete(u.id(), id, participantId); }

        @PostMapping("/{id}/participants/{participantId}/payments")
        public Participant addPayment(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long participantId, @Valid @RequestBody PaymentRequest r) {
            return participants.addPayment(u.id(), id, participantId, r);
        }

        @DeleteMapping("/{id}/participants/{participantId}/payments/{paymentId}")
        public Participant deletePayment(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long participantId, @PathVariable Long paymentId) {
            return participants.deletePayment(u.id(), id, participantId, paymentId);
        }

        // ---- invitations

        @PostMapping("/{id}/invitations") @ResponseStatus(HttpStatus.CREATED)
        public GeneratedInvitation invite(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody InvitationRequest r) { return planning.inviteToTrip(u.id(), id, r); }

        @PutMapping("/{id}/invitations/{invitationId}")
        public GeneratedInvitation editInvitation(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long invitationId, @Valid @RequestBody InvitationUpdate r) {
            return planning.editInvitation(trips.get(u.id(), id).getInvitations(), invitationId, r);
        }

        @DeleteMapping("/{id}/invitations/{invitationId}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
        public void deleteInvitation(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long invitationId) {
            List<GeneratedInvitation> list = trips.get(u.id(), id).getInvitations();
            list.removeIf(i -> i.getId().equals(invitationId));
        }
    }

    @RestController
    @RequestMapping("/api/participants")
    public static class ParticipantController {
        private final ParticipantService participants;

        public ParticipantController(ParticipantService participants) { this.participants = participants; }

        @GetMapping
        public ParticipantsResponse all(@AuthenticationPrincipal AuthUser u) {
            List<Participant> list = participants.all(u.id());
            return new ParticipantsResponse(list, participants.stats(list));
        }
    }

    @RestController
    @RequestMapping("/api/events")
    public static class EventController {
        private final EventService events;
        private final PlanningService planning;

        public EventController(EventService events, PlanningService planning) {
            this.events = events;
            this.planning = planning;
        }

        @GetMapping
        public List<EventSummary> list(@AuthenticationPrincipal AuthUser u) { return events.list(u.id()); }

        @PostMapping @ResponseStatus(HttpStatus.CREATED)
        public Event create(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody EventRequest r) { return events.create(u.id(), r); }

        @GetMapping("/{id}")
        public Event get(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) { return events.get(u.id(), id); }

        @PutMapping("/{id}")
        public Event update(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody EventRequest r) { return events.update(u.id(), id, r); }

        @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
        public void delete(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) { events.delete(u.id(), id); }

        @PostMapping("/{id}/generate")
        public Event generate(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) { return planning.generateEvent(u.id(), id); }

        @GetMapping("/{id}/budget")
        public BudgetSummary budget(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) { return events.budget(events.get(u.id(), id)); }

        @PutMapping("/{id}/schedule")
        public Event schedule(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody ScheduleRequest r) { return events.replaceSchedule(u.id(), id, r); }

        @PostMapping("/{id}/expenses")
        public BudgetSummary addExpense(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody ExpenseRequest r) { return events.saveExpense(u.id(), id, null, r); }

        @PutMapping("/{id}/expenses/{expenseId}")
        public BudgetSummary updateExpense(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long expenseId, @Valid @RequestBody ExpenseRequest r) {
            return events.saveExpense(u.id(), id, expenseId, r);
        }

        @DeleteMapping("/{id}/expenses/{expenseId}")
        public BudgetSummary deleteExpense(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long expenseId) { return events.deleteExpense(u.id(), id, expenseId); }

        @PostMapping("/{id}/tasks")
        public EventTask addTask(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody TaskRequest r) { return events.saveTask(u.id(), id, null, r); }

        @PutMapping("/{id}/tasks/{taskId}")
        public EventTask updateTask(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long taskId, @Valid @RequestBody TaskRequest r) {
            return events.saveTask(u.id(), id, taskId, r);
        }

        @DeleteMapping("/{id}/tasks/{taskId}") @ResponseStatus(HttpStatus.NO_CONTENT)
        public void deleteTask(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long taskId) { events.deleteTask(u.id(), id, taskId); }

        @PostMapping("/{id}/invitations") @ResponseStatus(HttpStatus.CREATED)
        public GeneratedInvitation invite(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody InvitationRequest r) { return planning.inviteToEvent(u.id(), id, r); }

        @PutMapping("/{id}/invitations/{invitationId}")
        public GeneratedInvitation editInvitation(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long invitationId, @Valid @RequestBody InvitationUpdate r) {
            return planning.editInvitation(events.get(u.id(), id).getInvitations(), invitationId, r);
        }

        @DeleteMapping("/{id}/invitations/{invitationId}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
        public void deleteInvitation(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable Long invitationId) {
            events.get(u.id(), id).getInvitations().removeIf(i -> i.getId().equals(invitationId));
        }
    }

    @RestController
    @RequestMapping("/api/vendors")
    public static class VendorController {
        private final VendorRepo vendors;
        private final ExpenseRepo expenses;
        private final UserRepo users;

        public VendorController(VendorRepo vendors, ExpenseRepo expenses, UserRepo users) {
            this.vendors = vendors;
            this.expenses = expenses;
            this.users = users;
        }

        @GetMapping
        public List<Vendor> list(@AuthenticationPrincipal AuthUser u) { return vendors.findByOwnerIdOrderByNameAsc(u.id()); }

        @PostMapping @ResponseStatus(HttpStatus.CREATED) @Transactional
        public Vendor create(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody VendorRequest r) {
            Vendor v = new Vendor();
            v.setOwner(users.getReferenceById(u.id()));
            return vendors.save(apply(v, r));
        }

        @PutMapping("/{id}") @Transactional
        public Vendor update(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @Valid @RequestBody VendorRequest r) {
            return apply(vendors.findByIdAndOwnerId(id, u.id()).orElseThrow(() -> new NotFoundException("Vendor")), r);
        }

        @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
        public void delete(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) {
            Vendor v = vendors.findByIdAndOwnerId(id, u.id()).orElseThrow(() -> new NotFoundException("Vendor"));
            expenses.detachVendor(v.getId());
            vendors.delete(v);
        }

        private static Vendor apply(Vendor v, VendorRequest r) {
            v.setName(r.name().trim());
            v.setCategory(r.category());
            v.setPhone(r.phone());
            v.setEmail(r.email() == null || r.email().isBlank() ? null : r.email());
            v.setNotes(r.notes());
            return v;
        }
    }
}
