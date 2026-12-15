package com.anandutsav.planner.domain;

import com.anandutsav.planner.domain.Enums.PaymentType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "payments", indexes = @Index(name = "idx_payments_participant", columnList = "participant_id"))
@Getter @Setter
public class Payment extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "participant_id") private Participant participant;
    @Column(nullable = false, precision = 14, scale = 2) private BigDecimal amount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private PaymentType type = PaymentType.PAYMENT;
    @Column(length = 40) private String method;
    @Column(nullable = false) private LocalDate paidOn;
    @Column(length = 300) private String note;
}
