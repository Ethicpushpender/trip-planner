package com.anandutsav.planner.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "event_schedule", indexes = @Index(name = "idx_schedule_event", columnList = "event_id"))
@Getter @Setter
public class EventScheduleItem extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "event_id") private Event event;
    private int position;
    @Column(length = 5) private String startTime;
    private int durationMinutes;
    @Column(nullable = false, length = 200) private String title;
    @Column(length = 1000) private String description;
    @Column(length = 30) private String segment;
}
