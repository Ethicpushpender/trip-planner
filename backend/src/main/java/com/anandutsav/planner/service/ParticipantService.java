package com.anandutsav.planner.service;

import static com.anandutsav.planner.common.Money.nz;

import com.anandutsav.planner.common.Money;
import com.anandutsav.planner.domain.Enums.*;
import com.anandutsav.planner.domain.Participant;
import com.anandutsav.planner.domain.Payment;
import com.anandutsav.planner.domain.Trip;
import com.anandutsav.planner.repo.Repositories.ParticipantRepo;
import com.anandutsav.planner.repo.Repositories.TripRepo;
import com.anandutsav.planner.web.Dtos.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Group participants and their payments. Personal data is only reachable through the owning user's trips. */
@Service
public class ParticipantService {
    private final TripService trips;
    private final TripRepo tripRepo;
    private final ParticipantRepo participants;

    public ParticipantService(TripService trips, TripRepo tripRepo, ParticipantRepo participants) {
        this.trips = trips;
        this.tripRepo = tripRepo;
        this.participants = participants;
    }

    @Transactional(readOnly = true)
    public List<Participant> all(Long userId) {
        return participants.findByTripOwnerIdOrderByNameAsc(userId);
    }

    public ParticipantStats stats(List<Participant> list) {
        int confirmed = 0;
        BigDecimal collected = BigDecimal.ZERO, due = BigDecimal.ZERO, outstanding = BigDecimal.ZERO;
        for (Participant p : list) {
            if (p.isConfirmed()) confirmed++;
            BigDecimal paid = p.getAmountPaid();
            collected = collected.add(paid);
            if (p.getPaymentStatus() != PaymentStatus.REFUNDED) {
                due = due.add(nz(p.getAmountDue()));
                outstanding = outstanding.add(nz(p.getAmountDue()).subtract(paid).max(BigDecimal.ZERO));
            }
        }
        return new ParticipantStats(list.size(), confirmed, list.size() - confirmed, Money.round(collected), Money.round(due), Money.round(outstanding));
    }

    @Transactional
    public Participant add(Long userId, Long tripId, ParticipantRequest r) {
        Trip t = trips.get(userId, tripId);
        Participant p = new Participant();
        p.setTrip(t);
        apply(p, r);
        if (p.getAmountDue() == null) {
            // Default share: the stated per-person price, else the current planned cost per person.
            BigDecimal share = t.getPerPersonBudget() != null ? t.getPerPersonBudget() : trips.budget(t).perPerson();
            if (share != null && share.signum() > 0) p.setAmountDue(share);
        }
        t.getParticipantList().add(p);
        tripRepo.flush();
        return p;
    }

    @Transactional
    public Participant update(Long userId, Long tripId, Long id, ParticipantRequest r) {
        Participant p = find(userId, tripId, id);
        apply(p, r);
        return p;
    }

    @Transactional
    public void delete(Long userId, Long tripId, Long id) {
        Trip t = trips.get(userId, tripId);
        t.getParticipantList().remove(TripService.find(t.getParticipantList(), id, "Participant"));
    }

    @Transactional
    public Participant addPayment(Long userId, Long tripId, Long id, PaymentRequest r) {
        Participant p = find(userId, tripId, id);
        Payment pay = new Payment();
        pay.setParticipant(p);
        pay.setAmount(Money.round(r.amount()));
        pay.setType(r.type() == null ? PaymentType.PAYMENT : r.type());
        pay.setMethod(r.method());
        pay.setPaidOn(r.paidOn() == null ? LocalDate.now() : r.paidOn());
        pay.setNote(r.note());
        p.getPayments().add(pay);
        refreshStatus(p);
        tripRepo.flush();
        return p;
    }

    @Transactional
    public Participant deletePayment(Long userId, Long tripId, Long id, Long paymentId) {
        Participant p = find(userId, tripId, id);
        p.getPayments().remove(TripService.find(p.getPayments(), paymentId, "Payment"));
        refreshStatus(p);
        return p;
    }

    private Participant find(Long userId, Long tripId, Long id) {
        return TripService.find(trips.get(userId, tripId).getParticipantList(), id, "Participant");
    }

    private static void apply(Participant p, ParticipantRequest r) {
        p.setName(r.name().trim());
        p.setMobile(blank(r.mobile()));
        p.setEmail(blank(r.email()));
        p.setAgeGroup(r.ageGroup() == null ? AgeGroup.ADULT : r.ageGroup());
        p.setEmergencyContact(blank(r.emergencyContact()));
        if (r.paymentStatus() != null) p.setPaymentStatus(r.paymentStatus());
        p.setConfirmed(r.confirmed());
        p.setAmountDue(r.amountDue());
        p.setSpecialRequirements(blank(r.specialRequirements()));
    }

    /** Derives the payment status from the recorded payments; a recorded payment also confirms the seat. */
    static void refreshStatus(Participant p) {
        BigDecimal paid = p.getAmountPaid();
        boolean refunded = p.getPayments().stream().anyMatch(x -> x.getType() == PaymentType.REFUND);
        long paymentCount = p.getPayments().stream().filter(x -> x.getType() == PaymentType.PAYMENT).count();
        if (refunded && paid.signum() <= 0) {
            p.setPaymentStatus(PaymentStatus.REFUNDED);
        } else if (paid.signum() <= 0) {
            p.setPaymentStatus(PaymentStatus.PENDING);
        } else if (p.getAmountDue() != null && p.getAmountDue().signum() > 0 && paid.compareTo(p.getAmountDue()) >= 0) {
            p.setPaymentStatus(PaymentStatus.FULLY_PAID);
        } else {
            p.setPaymentStatus(paymentCount <= 1 && !refunded ? PaymentStatus.ADVANCE_PAID : PaymentStatus.PARTIALLY_PAID);
        }
        if (paid.signum() > 0) p.setConfirmed(true);
    }

    public String csv(List<Participant> list, boolean withTrip) {
        StringBuilder sb = new StringBuilder("﻿");
        if (withTrip) sb.append("Trip,");
        sb.append("Name,Mobile,Email,Age group,Emergency contact,Confirmed,Payment status,Amount due,Amount paid,Outstanding,Special requirements\n");
        for (Participant p : list) {
            BigDecimal paid = p.getAmountPaid();
            BigDecimal outstanding = p.getPaymentStatus() == PaymentStatus.REFUNDED ? BigDecimal.ZERO : nz(p.getAmountDue()).subtract(paid).max(BigDecimal.ZERO);
            if (withTrip) sb.append(cell(p.getTripName())).append(',');
            sb.append(cell(p.getName())).append(',').append(cell(p.getMobile())).append(',').append(cell(p.getEmail())).append(',')
                    .append(p.getAgeGroup()).append(',').append(cell(p.getEmergencyContact())).append(',')
                    .append(p.isConfirmed() ? "Yes" : "No").append(',').append(p.getPaymentStatus()).append(',')
                    .append(p.getAmountDue() == null ? "" : p.getAmountDue().toPlainString()).append(',')
                    .append(paid.toPlainString()).append(',').append(outstanding.toPlainString()).append(',')
                    .append(cell(p.getSpecialRequirements())).append('\n');
        }
        return sb.toString();
    }

    /** Quotes a CSV cell and neutralises values a spreadsheet would run as a formula. */
    static String cell(String value) {
        if (value == null) return "";
        String v = value;
        if (!v.isEmpty()) {
            char c = v.charAt(0);
            boolean signThenNonNumber = (c == '+' || c == '-') && !v.substring(1).matches("[0-9 ()-]*");
            if (c == '=' || c == '@' || c == '\t' || c == '\r' || signThenNonNumber) v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
