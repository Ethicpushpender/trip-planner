package com.anandutsav.planner.repo;

import com.anandutsav.planner.domain.*;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repositories. Every owner-scoped finder takes the owner id so one user can never load another's data. */
public final class Repositories {
    private Repositories() {}

    public interface UserRepo extends JpaRepository<User, Long> {
        Optional<User> findByEmailIgnoreCase(String email);
        boolean existsByEmailIgnoreCase(String email);
    }

    public interface ProfileRepo extends JpaRepository<BusinessProfile, Long> {
        Optional<BusinessProfile> findByOwnerId(Long ownerId);
    }

    public interface TripRepo extends JpaRepository<Trip, Long> {
        List<Trip> findByOwnerIdOrderByDepartureDateDesc(Long ownerId);
        Optional<Trip> findByIdAndOwnerId(Long id, Long ownerId);
    }

    public interface EventRepo extends JpaRepository<Event, Long> {
        List<Event> findByOwnerIdOrderByEventDateDesc(Long ownerId);
        Optional<Event> findByIdAndOwnerId(Long id, Long ownerId);
    }

    public interface VendorRepo extends JpaRepository<Vendor, Long> {
        List<Vendor> findByOwnerIdOrderByNameAsc(Long ownerId);
        Optional<Vendor> findByIdAndOwnerId(Long id, Long ownerId);
    }

    public interface ExpenseRepo extends JpaRepository<Expense, Long> {
        @org.springframework.data.jpa.repository.Modifying
        @org.springframework.data.jpa.repository.Query("update Expense e set e.vendor = null where e.vendor.id = :vendorId")
        void detachVendor(@org.springframework.data.repository.query.Param("vendorId") Long vendorId);
    }

    public interface ParticipantRepo extends JpaRepository<Participant, Long> {
        List<Participant> findByTripOwnerIdOrderByNameAsc(Long ownerId);
    }
}
