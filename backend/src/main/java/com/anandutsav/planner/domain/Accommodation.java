package com.anandutsav.planner.domain;

import com.anandutsav.planner.domain.Enums.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "accommodation", indexes = @Index(name = "idx_accommodation_trip", columnList = "trip_id"))
@Getter @Setter
public class Accommodation extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "trip_id") private Trip trip;
    @Column(nullable = false, length = 150) private String name;
    @Column(length = 40) private String stayType;
    @Column(length = 300) private String locationHint;
    private int roomsRequired;
    @Column(length = 100) private String sharing;
    @Column(precision = 14, scale = 2) private BigDecimal roomCostPerNight;
    private int nights;
    @Column(length = 500) private String accessibilityNote;
    @Column(length = 500) private String distanceNote;
    private boolean recommended;
    private boolean selected;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 8) private Source source = Source.MANUAL;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private CostStatus status = CostStatus.ESTIMATE;
    @Column(length = 150) private String vendorName;
    @Column(length = 150) private String vendorContact;
    @Column(precision = 14, scale = 2) private BigDecimal quotedCost;

    public BigDecimal getEstimatedTotal() {
        if (roomCostPerNight == null) return null;
        return roomCostPerNight.multiply(BigDecimal.valueOf((long) roomsRequired * Math.max(1, nights)));
    }

    public BigDecimal getEffectiveCost() { return quotedCost != null ? quotedCost : getEstimatedTotal(); }
}
