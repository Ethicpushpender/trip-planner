package com.anandutsav.planner.service;

import com.anandutsav.planner.ai.model.AiModels.*;
import com.anandutsav.planner.common.Errors.NotFoundException;
import com.anandutsav.planner.common.Money;
import com.anandutsav.planner.domain.*;
import com.anandutsav.planner.domain.Enums.*;
import com.anandutsav.planner.repo.Repositories.EventRepo;
import com.anandutsav.planner.repo.Repositories.UserRepo;
import com.anandutsav.planner.service.BudgetCalculator.BudgetSummary;
import com.anandutsav.planner.web.Dtos.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Event planner mode: events with a schedule, budget lines, a checklist and invitations. */
@Service
public class EventService {
    private final EventRepo events;
    private final UserRepo users;
    private final AccountService accounts;
    private final TripService trips;
    private final BudgetCalculator calculator;

    public EventService(EventRepo events, UserRepo users, AccountService accounts, TripService trips, BudgetCalculator calculator) {
        this.events = events;
        this.users = users;
        this.accounts = accounts;
        this.trips = trips;
        this.calculator = calculator;
    }

    public Event get(Long userId, Long id) {
        return events.findByIdAndOwnerId(id, userId).orElseThrow(() -> new NotFoundException("Event"));
    }

    @Transactional(readOnly = true)
    public List<EventSummary> list(Long userId) {
        return events.findByOwnerIdOrderByEventDateDesc(userId).stream().map(this::summary).toList();
    }

    public EventSummary summary(Event e) {
        return new EventSummary(e.getId(), e.getName(), e.getEventType(), e.getEventDate(), e.getStartTime(), e.getVenue(), e.getAttendees(),
                e.getStatus(), e.getBudget(), budget(e).total(), e.getGeneratedAt() != null);
    }

    public BudgetSummary budget(Event e) {
        int days = (int) Math.max(1, Math.ceil(e.getDurationHours() / 24.0));
        return calculator.summarize(e.getExpenses(), e.getAttendees(), days, e.getBudget(), e.getContingencyPercent(), e.getAdvancePercent());
    }

    public EventContext context(Event e) {
        return new EventContext(e.getName(), e.getEventType().name(), e.getEventDate().toString(), e.getStartTime(), e.getVenue(),
                e.getAttendees(), e.getDurationHours(), e.getBudget() == null ? 0 : e.getBudget().doubleValue(), e.getNotes());
    }

    @Transactional
    public Event create(Long userId, EventRequest r) {
        Event e = new Event();
        e.setOwner(users.getReferenceById(userId));
        BusinessProfile profile = accounts.profile(userId);
        e.setContingencyPercent(profile.getDefaultContingencyPercent());
        e.setAdvancePercent(profile.getDefaultAdvancePercent());
        apply(e, r);
        return events.save(e);
    }

    @Transactional
    public Event update(Long userId, Long id, EventRequest r) {
        Event e = get(userId, id);
        apply(e, r);
        return e;
    }

    private static void apply(Event e, EventRequest r) {
        e.setName(r.name().trim());
        e.setEventType(r.eventType());
        e.setEventDate(r.eventDate());
        e.setStartTime(r.startTime() == null || r.startTime().isBlank() ? null : r.startTime());
        e.setVenue(r.venue().trim());
        e.setAttendees(r.attendees());
        e.setDurationHours(r.durationHours());
        e.setBudget(r.budget() != null && r.budget().signum() > 0 ? r.budget() : null);
        e.setNotes(r.notes());
        if (r.status() != null) e.setStatus(r.status());
        if (r.branded() != null) e.setBranded(r.branded());
        if (r.contingencyPercent() != null) e.setContingencyPercent(r.contingencyPercent());
        if (r.advancePercent() != null) e.setAdvancePercent(r.advancePercent());
    }

    @Transactional
    public void delete(Long userId, Long id) {
        events.delete(get(userId, id));
    }

    @Transactional
    public Event applyPlan(Long userId, Long id, EventPlan plan, String aiMode) {
        Event e = get(userId, id);
        e.getSchedule().clear();
        e.getExpenses().removeIf(x -> x.getSource() == Source.AI && x.getStatus() == CostStatus.ESTIMATE && x.getQuotedAmount() == null && x.getActualAmount() == null);
        e.getChecklist().removeIf(t -> !t.isDone());
        events.flush();

        int pos = 0;
        for (ScheduleEntry s : plan.schedule()) {
            EventScheduleItem item = new EventScheduleItem();
            item.setEvent(e);
            item.setPosition(pos++);
            item.setStartTime(s.startTime() != null && s.startTime().matches("\\d{2}:\\d{2}") ? s.startTime() : null);
            item.setDurationMinutes(s.durationMinutes());
            item.setTitle(TripService.cut(s.title(), 200));
            item.setDescription(TripService.cut(s.description(), 1000));
            item.setSegment(TripService.cut(s.segment(), 30));
            e.getSchedule().add(item);
        }
        for (ExpenseLine l : plan.budget()) {
            Expense x = new Expense();
            x.setEvent(e);
            x.setCategory(TripService.parse(ExpenseCategory.class, l.category(), ExpenseCategory.MISCELLANEOUS));
            x.setDescription(TripService.cut(l.description(), 300));
            x.setBasis(TripService.parse(CostBasis.class, l.basis(), CostBasis.FIXED));
            x.setUnitAmount(Money.of(l.unitAmount()));
            x.setSource(Source.AI);
            x.setNotes(TripService.cut(l.rationale(), 1000));
            e.getExpenses().add(x);
        }
        for (ChecklistEntry c : plan.checklist()) {
            boolean exists = e.getChecklist().stream().anyMatch(t -> t.getTitle().equalsIgnoreCase(c.title().trim()));
            if (exists) continue;
            EventTask t = new EventTask();
            t.setEvent(e);
            t.setCategory(TripService.cut(c.category(), 60));
            t.setTitle(TripService.cut(c.title(), 250));
            e.getChecklist().add(t);
        }
        e.setPlanNotes(plan.notes() == null ? null : TripService.cut(String.join("\n", plan.notes()), 2000));
        e.setAiMode(aiMode);
        e.setGeneratedAt(Instant.now());
        if (e.getStatus() == TripStatus.DRAFT) e.setStatus(TripStatus.PLANNED);
        events.flush();
        return e;
    }

    @Transactional
    public Event replaceSchedule(Long userId, Long id, ScheduleRequest r) {
        Event e = get(userId, id);
        e.getSchedule().clear();
        events.flush();
        int pos = 0;
        for (ScheduleItemRequest s : r.items()) {
            EventScheduleItem item = new EventScheduleItem();
            item.setEvent(e);
            item.setPosition(pos++);
            item.setStartTime(s.startTime() == null || s.startTime().isBlank() ? null : s.startTime());
            item.setDurationMinutes(s.durationMinutes());
            item.setTitle(s.title().trim());
            item.setDescription(s.description());
            item.setSegment(s.segment());
            e.getSchedule().add(item);
        }
        events.flush();
        return e;
    }

    @Transactional
    public BudgetSummary saveExpense(Long userId, Long eventId, Long expenseId, ExpenseRequest r) {
        Event e = get(userId, eventId);
        Expense x = expenseId == null ? new Expense() : TripService.find(e.getExpenses(), expenseId, "Expense");
        if (expenseId == null) {
            x.setEvent(e);
            e.getExpenses().add(x);
        }
        TripService.applyExpense(x, r, trips.vendor(userId, r.vendorId()));
        events.flush();
        return budget(e);
    }

    @Transactional
    public BudgetSummary deleteExpense(Long userId, Long eventId, Long expenseId) {
        Event e = get(userId, eventId);
        e.getExpenses().remove(TripService.find(e.getExpenses(), expenseId, "Expense"));
        return budget(e);
    }

    @Transactional
    public EventTask saveTask(Long userId, Long eventId, Long taskId, TaskRequest r) {
        Event e = get(userId, eventId);
        EventTask t = taskId == null ? new EventTask() : TripService.find(e.getChecklist(), taskId, "Task");
        if (taskId == null) {
            t.setEvent(e);
            e.getChecklist().add(t);
        }
        t.setCategory(r.category().trim());
        t.setTitle(r.title().trim());
        t.setDone(r.done());
        events.flush();
        return t;
    }

    @Transactional
    public void deleteTask(Long userId, Long eventId, Long taskId) {
        Event e = get(userId, eventId);
        e.getChecklist().remove(TripService.find(e.getChecklist(), taskId, "Task"));
    }

    static BigDecimal nz(BigDecimal v) { return Money.nz(v); }
}
