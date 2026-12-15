package com.anandutsav.planner.domain;

import com.anandutsav.planner.domain.Enums.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "participants", indexes = @Index(name = "idx_participants_trip", columnList = "trip_id"))
@Getter @Setter
public class Participant extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "trip_id") private Trip trip;
    @Column(nullable = false, length = 120) private String name;
    @Column(length = 30) private String mobile;
    @Column(length = 190) private String email;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private AgeGroup ageGroup = AgeGroup.ADULT;
    @Column(length = 200) private String emergencyContact;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private PaymentStatus paymentStatus = PaymentStatus.PENDING;
    private boolean confirmed;
    @Column(precision = 14, scale = 2) private BigDecimal amountDue;
    @Column(length = 500) private String specialRequirements;
    @OneToMany(mappedBy = "participant", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id ASC")
    private List<Payment> payments = new ArrayList<>();

    /** Payments minus refunds. */
    public BigDecimal getAmountPaid() {
        BigDecimal sum = BigDecimal.ZERO;
        for (Payment p : payments) sum = p.getType() == PaymentType.REFUND ? sum.subtract(p.getAmount()) : sum.add(p.getAmount());
        return sum;
    }

    public Long getTripId() { return trip == null ? null : trip.getId(); }
    public String getTripName() { return trip == null ? null : trip.getName(); }
}
