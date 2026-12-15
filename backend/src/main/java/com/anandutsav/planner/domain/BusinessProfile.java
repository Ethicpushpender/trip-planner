package com.anandutsav.planner.domain;

import com.anandutsav.planner.common.StringListConverter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "business_profiles")
@Getter @Setter
public class BusinessProfile extends BaseEntity {
    @JsonIgnore @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "owner_id", unique = true)
    private User owner;
    @Column(nullable = false, length = 120) private String businessName;
    @Column(length = 200) private String tagline;
    @Convert(converter = StringListConverter.class) @Column(length = 1000) private List<String> services = new ArrayList<>();
    @Column(length = 200) private String website;
    @Column(length = 100) private String instagram;
    @Column(length = 30) private String whatsappNumber;
    @Column(length = 30) private String phone;
    @Column(length = 190) private String email;
    @Column(length = 500) private String address;
    /** Logo as a data: URL (PNG/JPEG) so no file storage is needed. */
    @Column(columnDefinition = "LONGTEXT") private String logoDataUrl;
    @Column(length = 9) private String primaryColor;
    @Column(length = 9) private String accentColor;
    @Column(columnDefinition = "TEXT") private String defaultTerms;
    @Column(columnDefinition = "TEXT") private String invitationFooter;
    @Column(length = 60) private String defaultGreeting;
    private double defaultAdvancePercent;
    private double defaultContingencyPercent;
}
