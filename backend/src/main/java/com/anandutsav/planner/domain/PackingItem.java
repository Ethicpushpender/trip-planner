package com.anandutsav.planner.domain;

import com.anandutsav.planner.domain.Enums.Source;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** One line of the trip's packing checklist (the checklist is the trip's ordered item collection). */
@Entity @Table(name = "packing_items", indexes = @Index(name = "idx_packing_trip", columnList = "trip_id"))
@Getter @Setter
public class PackingItem extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "trip_id") private Trip trip;
    @Column(nullable = false, length = 60) private String category;
    @Column(nullable = false, length = 200) private String name;
    @Column(length = 300) private String note;
    private boolean packed;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 8) private Source source = Source.MANUAL;
}
