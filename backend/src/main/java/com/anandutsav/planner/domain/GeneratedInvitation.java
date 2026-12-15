package com.anandutsav.planner.domain;

import com.anandutsav.planner.domain.Enums.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "generated_invitations", indexes = {@Index(name = "idx_invites_trip", columnList = "trip_id"), @Index(name = "idx_invites_event", columnList = "event_id")})
@Getter @Setter
public class GeneratedInvitation extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "trip_id") private Trip trip;
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "event_id") private Event event;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 14) private InvitationStyle style;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private Language language;
    private boolean branded;
    @Column(nullable = false, columnDefinition = "TEXT") private String message;
    @Column(length = 60) private String aiMode;
    private boolean edited;
}
