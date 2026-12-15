package com.anandutsav.planner.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "vendors", indexes = @Index(name = "idx_vendors_owner", columnList = "owner_id"))
@Getter @Setter
public class Vendor extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "owner_id") private User owner;
    @Column(nullable = false, length = 150) private String name;
    @Column(length = 60) private String category;
    @Column(length = 30) private String phone;
    @Column(length = 190) private String email;
    @Column(length = 1000) private String notes;
}
