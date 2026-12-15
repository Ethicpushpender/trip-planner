package com.anandutsav.planner.domain;

import com.anandutsav.planner.domain.Enums.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/** A budget line of a trip or an event. Exactly one of trip / event is set. */
@Entity
@Table(name = "expenses", indexes = {@Index(name = "idx_expenses_trip", columnList = "trip_id"), @Index(name = "idx_expenses_event", columnList = "event_id")})
@Getter @Setter
public class Expense extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "trip_id") private Trip trip;
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "event_id") private Event event;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private ExpenseCategory category;
    @Column(nullable = false, length = 300) private String description;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private CostBasis basis = CostBasis.FIXED;
    @Column(nullable = false, precision = 14, scale = 2) private BigDecimal unitAmount = BigDecimal.ZERO;
    /** Total quoted by a vendor; when present it replaces the estimate. */
    @Column(precision = 14, scale = 2) private BigDecimal quotedAmount;
    /** Money actually spent. */
    @Column(precision = 14, scale = 2) private BigDecimal actualAmount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private CostStatus status = CostStatus.ESTIMATE;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 8) private Source source = Source.MANUAL;
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "vendor_id") private Vendor vendor;
    @Column(length = 1000) private String notes;

    public Long getVendorId() { return vendor == null ? null : vendor.getId(); }
    public String getVendorName() { return vendor == null ? null : vendor.getName(); }
}
