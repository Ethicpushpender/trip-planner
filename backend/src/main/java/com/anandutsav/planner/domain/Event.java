package com.anandutsav.planner.domain;

import com.anandutsav.planner.domain.Enums.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "events", indexes = {@Index(name = "idx_events_owner", columnList = "owner_id"), @Index(name = "idx_events_date", columnList = "eventDate")})
@Getter @Setter
public class Event extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "owner_id") private User owner;
    @Column(nullable = false, length = 150) private String name;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private EventType eventType;
    @Column(nullable = false) private LocalDate eventDate;
    @Column(length = 5) private String startTime;
    @Column(nullable = false, length = 250) private String venue;
    @Column(nullable = false) private int attendees;
    @Column(nullable = false) private double durationHours;
    @Column(precision = 14, scale = 2) private BigDecimal budget;
    private double contingencyPercent;
    private double advancePercent;
    @Column(length = 2000) private String notes;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private TripStatus status = TripStatus.DRAFT;
    private boolean branded;
    @Column(length = 60) private String aiMode;
    private Instant generatedAt;
    @Column(length = 2000) private String planNotes;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("position ASC")
    private List<EventScheduleItem> schedule = new ArrayList<>();
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id ASC")
    private List<Expense> expenses = new ArrayList<>();
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id ASC")
    private List<EventTask> checklist = new ArrayList<>();
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id DESC")
    private List<GeneratedInvitation> invitations = new ArrayList<>();
}
