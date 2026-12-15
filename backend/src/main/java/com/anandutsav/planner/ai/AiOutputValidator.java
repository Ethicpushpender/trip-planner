package com.anandutsav.planner.ai;

import com.anandutsav.planner.ai.model.AiModels.*;
import com.anandutsav.planner.common.Errors.AiException;
import com.anandutsav.planner.domain.Enums.*;
import java.util.List;
import org.springframework.stereotype.Component;

/** Rejects AI output that is structurally unusable before anything is saved. Applies to live and mock mode alike. */
@Component
public class AiOutputValidator {

    public void analysis(TripAnalysis a) {
        require(a != null && notBlank(a.summary()), "analysis has no summary");
    }

    public void itinerary(ItineraryPlan plan, int expectedDays) {
        require(plan != null && plan.days() != null, "itinerary is empty");
        require(plan.days().size() == expectedDays, "itinerary has " + plan.days().size() + " days, expected " + expectedDays);
        for (int i = 0; i < plan.days().size(); i++) {
            DayPlan d = plan.days().get(i);
            require(d.dayNumber() == i + 1, "day numbers must run 1.." + expectedDays);
            require(d.activities() != null && !d.activities().isEmpty(), "day " + d.dayNumber() + " has no activities");
            for (ActivityPlan a : d.activities()) {
                require(notBlank(a.title()), "an activity on day " + d.dayNumber() + " has no title");
                require(a.durationMinutes() >= 0 && a.durationMinutes() <= 24 * 60, "activity duration out of range");
                require(isEnum(TimeOfDay.class, a.timeOfDay()), "unknown time of day: " + a.timeOfDay());
            }
        }
    }

    public void expenseLines(List<ExpenseLine> lines) {
        require(lines != null && !lines.isEmpty(), "budget has no lines");
        for (ExpenseLine l : lines) {
            require(isEnum(ExpenseCategory.class, l.category()), "unknown expense category: " + l.category());
            require(isEnum(CostBasis.class, l.basis()), "unknown cost basis: " + l.basis());
            require(notBlank(l.description()), "an expense line has no description");
            require(Double.isFinite(l.unitAmount()) && l.unitAmount() >= 0 && l.unitAmount() < 1e10, "expense amount out of range");
        }
    }

    public void transport(TransportPlan plan) {
        require(plan != null && plan.options() != null && !plan.options().isEmpty(), "no transport options");
        for (TransportOption o : plan.options()) {
            require(notBlank(o.vehicleType()), "transport option without vehicle type");
            require(o.vehiclesRequired() >= 1 && o.vehiclesRequired() <= 500, "vehicle count out of range");
            require(Double.isFinite(o.estimatedCost()) && o.estimatedCost() >= 0, "transport cost out of range");
            require(Double.isFinite(o.approxDistanceKm()) && o.approxDistanceKm() >= 0, "distance out of range");
        }
    }

    public void stay(StayPlan plan, boolean stayRequired) {
        require(plan != null && plan.options() != null, "no accommodation options");
        require(!stayRequired || !plan.options().isEmpty(), "no accommodation options");
        for (StayOption o : plan.options()) {
            require(notBlank(o.name()), "accommodation option without a name");
            require(o.roomsRequired() >= 0 && o.roomsRequired() <= 5000, "room count out of range");
            require(Double.isFinite(o.approxRoomCostPerNight()) && o.approxRoomCostPerNight() >= 0, "room cost out of range");
        }
    }

    public void packing(PackingPlan plan) {
        require(plan != null && plan.items() != null && !plan.items().isEmpty(), "packing list is empty");
        for (PackingEntry e : plan.items()) require(notBlank(e.name()) && notBlank(e.category()), "packing item without name or category");
    }

    public void invitation(InvitationText text) {
        require(text != null && notBlank(text.message()), "invitation is empty");
        require(text.message().length() <= 6000, "invitation is too long for WhatsApp sharing");
    }

    public void event(EventPlan plan) {
        require(plan != null && plan.schedule() != null && !plan.schedule().isEmpty(), "event schedule is empty");
        for (ScheduleEntry s : plan.schedule()) {
            require(notBlank(s.title()), "schedule entry without a title");
            require(s.durationMinutes() >= 0 && s.durationMinutes() <= 24 * 60, "schedule duration out of range");
        }
        expenseLines(plan.budget());
        require(plan.checklist() != null && !plan.checklist().isEmpty(), "event checklist is empty");
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }

    private static <E extends Enum<E>> boolean isEnum(Class<E> type, String value) {
        if (value == null) return false;
        try {
            Enum.valueOf(type, value.trim().toUpperCase());
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static void require(boolean ok, String problem) {
        if (!ok) throw new AiException("AI output failed validation: " + problem);
    }
}
