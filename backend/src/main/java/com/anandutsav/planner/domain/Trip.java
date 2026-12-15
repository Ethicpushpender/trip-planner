package com.anandutsav.planner.domain;

import com.anandutsav.planner.ai.model.AiModels.TripAnalysis;
import com.anandutsav.planner.common.StringListConverter;
import com.anandutsav.planner.domain.Enums.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "trips", indexes = {@Index(name = "idx_trips_owner", columnList = "owner_id"), @Index(name = "idx_trips_departure", columnList = "departureDate")})
@Getter @Setter
public class Trip extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "owner_id")
    private User owner;

    @Column(nullable = false, length = 150) private String name;
    @Column(nullable = false, length = 150) private String destination;
    @Column(nullable = false, length = 150) private String startLocation;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private TripType tripType;
    @Column(nullable = false) private LocalDate departureDate;
    @Column(nullable = false) private LocalDate returnDate;
    @Column(nullable = false) private int participants;
    private int children;
    private int seniors;

    @Column(precision = 14, scale = 2) private BigDecimal totalBudget;
    @Column(precision = 14, scale = 2) private BigDecimal perPersonBudget;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private BudgetTier budgetTier = BudgetTier.STANDARD;
    private double contingencyPercent;
    private double advancePercent;

    @Convert(converter = StringListConverter.class) @Column(length = 200) private List<String> transportModes = new ArrayList<>();
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private AccommodationType accommodationType = AccommodationType.STANDARD_HOTEL;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private FoodPreference foodPreference = FoodPreference.VEGETARIAN;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Pace pace = Pace.MODERATE;
    @Convert(converter = StringListConverter.class) @Column(length = 300) private List<String> specialRequirements = new ArrayList<>();
    @Column(length = 2000) private String additionalInstructions;

    /** One-way road distance. Only ever set from the organizer's input or a travel-data provider. */
    private Double distanceKm;
    @Column(length = 120) private String distanceSource;
    /** One-way driving time reported by a travel-data provider, if any. */
    private Integer driveMinutes;
    @Column(length = 200) private String meetingPoint;

    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private TripStatus status = TripStatus.DRAFT;
    private boolean branded;

    @Convert(converter = TripAnalysisConverter.class) @Column(columnDefinition = "TEXT") private TripAnalysis analysis;
    @Column(length = 60) private String aiMode;
    private Instant generatedAt;

    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("dayNumber ASC")
    private List<TripDay> days = new ArrayList<>();
    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id ASC")
    private List<Expense> expenses = new ArrayList<>();
    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id ASC")
    private List<Transportation> transports = new ArrayList<>();
    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id ASC")
    private List<Accommodation> accommodations = new ArrayList<>();
    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id ASC")
    private List<PackingItem> packingItems = new ArrayList<>();
    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id ASC")
    private List<Participant> participantList = new ArrayList<>();
    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("id DESC")
    private List<GeneratedInvitation> invitations = new ArrayList<>();

    public int getDurationDays() {
        if (departureDate == null || returnDate == null) return 1;
        return (int) ChronoUnit.DAYS.between(departureDate, returnDate) + 1;
    }

    public int getNights() { return Math.max(0, getDurationDays() - 1); }

    /** Total budget if given, otherwise per-person budget multiplied by the current group size. */
    public BigDecimal getEffectiveBudget() {
        if (totalBudget != null && totalBudget.signum() > 0) return totalBudget;
        if (perPersonBudget != null) return perPersonBudget.multiply(BigDecimal.valueOf(participants));
        return BigDecimal.ZERO;
    }
}
