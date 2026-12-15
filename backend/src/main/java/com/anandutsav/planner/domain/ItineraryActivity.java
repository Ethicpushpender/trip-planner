package com.anandutsav.planner.domain;

import com.anandutsav.planner.domain.Enums.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "itinerary_activities", indexes = @Index(name = "idx_activities_day", columnList = "day_id"))
@Getter @Setter
public class ItineraryActivity extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "day_id")
    private TripDay day;
    private int position;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private TimeOfDay timeOfDay;
    @Column(length = 20) private String startTime;
    private int durationMinutes;
    @Column(nullable = false, length = 200) private String title;
    @Column(length = 1500) private String description;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private ActivityType type = ActivityType.ACTIVITY;
    @Column(length = 200) private String travelTimeFromPrevious;
    /** True when timings, opening days or availability must be confirmed by the organizer. */
    private boolean needsConfirmation;
    @Column(length = 500) private String confirmationNote;
}
