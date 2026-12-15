package com.anandutsav.planner.service;

import com.anandutsav.planner.common.Errors.BadRequestException;
import com.anandutsav.planner.common.Errors.NotFoundException;
import com.anandutsav.planner.config.SecurityConfig.JwtService;
import com.anandutsav.planner.domain.BusinessProfile;
import com.anandutsav.planner.domain.User;
import com.anandutsav.planner.repo.Repositories.ProfileRepo;
import com.anandutsav.planner.repo.Repositories.UserRepo;
import com.anandutsav.planner.web.Dtos.*;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Accounts and the per-account business profile (pre-filled with the AnandUtsav preset). */
@Service
public class AccountService {
    private final UserRepo users;
    private final ProfileRepo profiles;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AccountService(UserRepo users, ProfileRepo profiles, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.profiles = profiles;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) throw new BadRequestException("An account with this email already exists. Sign in instead.");
        User u = new User();
        u.setName(req.name().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(req.password()));
        users.save(u);
        profiles.save(anandUtsavPreset(new BusinessProfile(), u));
        return token(u);
    }

    public AuthResponse login(LoginRequest req) {
        User u = users.findByEmailIgnoreCase(req.email().trim()).orElse(null);
        if (u == null || !encoder.matches(req.password(), u.getPasswordHash())) throw new BadRequestException("Email or password is incorrect.");
        return token(u);
    }

    public UserInfo me(Long userId) {
        User u = users.findById(userId).orElseThrow(() -> new NotFoundException("Account"));
        return new UserInfo(u.getId(), u.getName(), u.getEmail());
    }

    private AuthResponse token(User u) {
        return new AuthResponse(jwt.issue(u.getId(), u.getEmail()), new UserInfo(u.getId(), u.getName(), u.getEmail()));
    }

    @Transactional
    public BusinessProfile profile(Long userId) {
        return profiles.findByOwnerId(userId).orElseGet(() -> profiles.save(anandUtsavPreset(new BusinessProfile(), users.getReferenceById(userId))));
    }

    @Transactional
    public BusinessProfile updateProfile(Long userId, ProfileRequest r) {
        BusinessProfile p = profile(userId);
        p.setBusinessName(r.businessName().trim());
        p.setTagline(r.tagline());
        p.setServices(r.services() == null ? new ArrayList<>() : new ArrayList<>(r.services().stream().map(s -> s.replace(",", " ").trim()).filter(s -> !s.isEmpty()).toList()));
        p.setWebsite(r.website());
        p.setInstagram(r.instagram());
        p.setWhatsappNumber(blankToNull(r.whatsappNumber()));
        p.setPhone(blankToNull(r.phone()));
        p.setEmail(blankToNull(r.email()));
        p.setAddress(blankToNull(r.address()));
        p.setLogoDataUrl(blankToNull(r.logoDataUrl()));
        p.setPrimaryColor(blankToNull(r.primaryColor()));
        p.setAccentColor(blankToNull(r.accentColor()));
        p.setDefaultTerms(blankToNull(r.defaultTerms()));
        p.setInvitationFooter(blankToNull(r.invitationFooter()));
        p.setDefaultGreeting(blankToNull(r.defaultGreeting()));
        p.setDefaultAdvancePercent(r.defaultAdvancePercent());
        p.setDefaultContingencyPercent(r.defaultContingencyPercent());
        return p;
    }

    @Transactional
    public BusinessProfile resetProfile(Long userId) {
        return anandUtsavPreset(profile(userId), null);
    }

    /**
     * The predefined AnandUtsav profile. Only the publicly stated identity is filled in; contact numbers,
     * terms, advance percentage and booking policies are left empty for the business to enter.
     */
    static BusinessProfile anandUtsavPreset(BusinessProfile p, User owner) {
        if (owner != null) p.setOwner(owner);
        p.setBusinessName("AnandUtsav");
        p.setTagline("Travel and Event Planner");
        p.setServices(new ArrayList<>(List.of("Spiritual Tours", "Travel Planning", "Corporate Retreats", "Family Celebrations", "Seminar Management", "Religious Events")));
        p.setWebsite("https://anandutsav.in");
        p.setInstagram("@anandutsav.official");
        p.setWhatsappNumber(null);
        p.setPhone(null);
        p.setEmail(null);
        p.setAddress(null);
        p.setLogoDataUrl(null);
        p.setPrimaryColor("#12343b");
        p.setAccentColor("#f2a007");
        p.setDefaultTerms(null);
        p.setInvitationFooter(null);
        p.setDefaultGreeting("Hare Krishna");
        p.setDefaultAdvancePercent(0);
        p.setDefaultContingencyPercent(10);
        return p;
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
