package com.anandutsav.planner.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "users", uniqueConstraints = @UniqueConstraint(name = "uk_users_email", columnNames = "email"))
@Getter @Setter
public class User extends BaseEntity {
    @Column(nullable = false, length = 190) private String email;
    @JsonIgnore @Column(nullable = false, length = 100) private String passwordHash;
    @Column(nullable = false, length = 120) private String name;
}
