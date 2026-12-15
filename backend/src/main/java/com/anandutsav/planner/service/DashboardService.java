package com.anandutsav.planner.service;

import com.anandutsav.planner.common.Money;
import com.anandutsav.planner.domain.Enums.TripStatus;
import com.anandutsav.planner.web.Dtos.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private final TripService trips;
    private final EventService events;

    public DashboardService(TripService trips, EventService events) {
        this.trips = trips;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(Long userId) {
        LocalDate today = LocalDate.now();
        List<TripSummary> all = trips.list(userId);
        List<EventSummary> allEvents = events.list(userId);

        int upcoming = 0, completed = 0, people = 0;
        BigDecimal budget = BigDecimal.ZERO, estimated = BigDecimal.ZERO, actual = BigDecimal.ZERO;
        List<CalendarEntry> calendar = new ArrayList<>();
        for (TripSummary t : all) {
            if (t.status() == TripStatus.CANCELLED) continue;
            boolean done = t.status() == TripStatus.COMPLETED || t.returnDate().isBefore(today);
            if (done) completed++;
            else upcoming++;
            people += t.participants();
            budget = budget.add(Money.nz(t.budget()));
            estimated = estimated.add(Money.nz(t.plannedTotal()));
            actual = actual.add(Money.nz(t.actualTotal()));
            calendar.add(new CalendarEntry("TRIP", t.id(), t.name(), t.departureDate(), t.returnDate()));
        }
        for (EventSummary e : allEvents) {
            if (e.status() != TripStatus.CANCELLED) calendar.add(new CalendarEntry("EVENT", e.id(), e.name(), e.eventDate(), e.eventDate()));
        }

        List<TripSummary> recent = all.stream().sorted(Comparator.comparing(TripSummary::id).reversed()).limit(5).toList();
        List<EventSummary> upcomingEvents = allEvents.stream()
                .filter(e -> !e.eventDate().isBefore(today) && e.status() != TripStatus.CANCELLED)
                .sorted(Comparator.comparing(EventSummary::eventDate)).limit(5).toList();

        return new Dashboard(all.size(), upcoming, completed, people, Money.round(budget), Money.round(estimated), Money.round(actual),
                Money.div(estimated, people), allEvents.size(), recent, upcomingEvents, calendar);
    }
}
