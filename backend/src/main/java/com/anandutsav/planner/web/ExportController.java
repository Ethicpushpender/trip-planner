package com.anandutsav.planner.web;

import com.anandutsav.planner.common.Errors.NotFoundException;
import com.anandutsav.planner.config.SecurityConfig.AuthUser;
import com.anandutsav.planner.domain.BusinessProfile;
import com.anandutsav.planner.domain.Event;
import com.anandutsav.planner.domain.Participant;
import com.anandutsav.planner.domain.Trip;
import com.anandutsav.planner.export.PdfService;
import com.anandutsav.planner.service.AccountService;
import com.anandutsav.planner.service.EventService;
import com.anandutsav.planner.service.ParticipantService;
import com.anandutsav.planner.service.TripService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** PDF and CSV downloads. */
@RestController
@RequestMapping("/api")
public class ExportController {
    private final TripService trips;
    private final EventService events;
    private final ParticipantService participants;
    private final AccountService accounts;
    private final PdfService pdf;

    public ExportController(TripService trips, EventService events, ParticipantService participants, AccountService accounts, PdfService pdf) {
        this.trips = trips;
        this.events = events;
        this.participants = participants;
        this.accounts = accounts;
        this.pdf = pdf;
    }

    @GetMapping("/trips/{id}/export/{type}.pdf")
    public ResponseEntity<byte[]> tripPdf(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable String type) {
        Trip t = trips.get(u.id(), id);
        BusinessProfile p = accounts.profile(u.id());
        byte[] bytes = switch (type) {
            case "itinerary" -> pdf.itinerary(t, p);
            case "budget" -> pdf.budget("Cost Breakdown", t.getName(), pdf.tripFacts(t), trips.budget(t), p, t.isBranded(), t.getAiMode());
            case "participants" -> pdf.participants(t, t.getParticipantList(), participants.stats(t.getParticipantList()), p);
            case "packing" -> pdf.packing(t, p);
            case "quotation" -> pdf.quotation(t, trips.budget(t), p);
            default -> throw new NotFoundException("Export type");
        };
        return file(bytes, MediaType.APPLICATION_PDF, slug(t.getName()) + "-" + type + ".pdf");
    }

    @GetMapping("/events/{id}/export/{type}.pdf")
    public ResponseEntity<byte[]> eventPdf(@AuthenticationPrincipal AuthUser u, @PathVariable Long id, @PathVariable String type) {
        Event e = events.get(u.id(), id);
        BusinessProfile p = accounts.profile(u.id());
        byte[] bytes = switch (type) {
            case "schedule" -> pdf.eventSchedule(e, p);
            case "budget" -> pdf.budget("Event Budget", e.getName(), pdf.eventFacts(e), events.budget(e), p, e.isBranded(), e.getAiMode());
            default -> throw new NotFoundException("Export type");
        };
        return file(bytes, MediaType.APPLICATION_PDF, slug(e.getName()) + "-" + type + ".pdf");
    }

    @GetMapping("/trips/{id}/participants.csv")
    public ResponseEntity<byte[]> tripCsv(@AuthenticationPrincipal AuthUser u, @PathVariable Long id) {
        Trip t = trips.get(u.id(), id);
        return file(participants.csv(t.getParticipantList(), false).getBytes(StandardCharsets.UTF_8), MediaType.parseMediaType("text/csv; charset=UTF-8"), slug(t.getName()) + "-participants.csv");
    }

    @GetMapping("/participants.csv")
    public ResponseEntity<byte[]> allCsv(@AuthenticationPrincipal AuthUser u) {
        List<Participant> list = participants.all(u.id());
        return file(participants.csv(list, true).getBytes(StandardCharsets.UTF_8), MediaType.parseMediaType("text/csv; charset=UTF-8"), "participants.csv");
    }

    private static ResponseEntity<byte[]> file(byte[] bytes, MediaType type, String name) {
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(bytes);
    }

    private static String slug(String name) {
        String s = name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return s.isEmpty() ? "export" : s.substring(0, Math.min(s.length(), 60));
    }
}
