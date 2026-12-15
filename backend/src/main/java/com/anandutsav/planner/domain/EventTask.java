package com.anandutsav.planner.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "event_tasks", indexes = @Index(name = "idx_tasks_event", columnList = "event_id"))
@Getter @Setter
public class EventTask extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "event_id") private Event event;
    @Column(nullable = false, length = 60) private String category;
    @Column(nullable = false, length = 250) private String title;
    private boolean done;
}
