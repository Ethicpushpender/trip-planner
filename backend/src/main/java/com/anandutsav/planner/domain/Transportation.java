package com.anandutsav.planner.domain;

import com.anandutsav.planner.domain.Enums.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "transportation", indexes = @Index(name = "idx_transport_trip", columnList = "trip_id"))
@Getter @Setter
public class Transportation extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "trip_id") private Trip trip;
    @Column(nullable = false, length = 80) private String vehicleType;
    private int vehiclesRequired = 1;
    private int seatsPerVehicle;
    private Double distanceKm;
    @Column(length = 200) private String estimatedDuration;
    @Column(precision = 14, scale = 2) private BigDecimal estimatedCost;
    @Column(length = 500) private String costBasis;
    @Column(length = 500) private String luggageNote;
    @Column(length = 500) private String convenienceNote;
    private boolean recommended;
    private boolean selected;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 8) private Source source = Source.MANUAL;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private CostStatus status = CostStatus.ESTIMATE;
    @Column(length = 150) private String vendorName;
    @Column(length = 150) private String vendorContact;
    @Column(precision = 14, scale = 2) private BigDecimal quotedCost;

    public BigDecimal getEffectiveCost() { return quotedCost != null ? quotedCost : estimatedCost; }
}
