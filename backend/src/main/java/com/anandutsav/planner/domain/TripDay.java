package com.anandutsav.planner.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "trip_days", indexes = @Index(name = "idx_trip_days_trip", columnList = "trip_id"))
@Getter @Setter
public class TripDay extends BaseEntity {
    @JsonIgnore @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "trip_id")
    private Trip trip;
    @Column(nullable = false) private int dayNumber;
    private LocalDate date;
    @Column(length = 200) private String title;
    @Column(length = 200) private String location;
    @Column(length = 1000) private String mealSuggestions;
    @Column(length = 1000) private String accommodationSuggestion;
    @Column(length = 2000) private String travelNotes;
    @OneToMany(mappedBy = "day", cascade = CascadeType.ALL, orphanRemoval = true) @OrderBy("position ASC")
    private List<ItineraryActivity> activities = new ArrayList<>();
}
