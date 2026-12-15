package com.anandutsav.planner.export;

import static com.anandutsav.planner.common.Money.fmt;

import com.anandutsav.planner.ai.AiGateway;
import com.anandutsav.planner.domain.*;
import com.anandutsav.planner.domain.Enums.*;
import com.anandutsav.planner.service.BudgetCalculator.BudgetSummary;
import com.anandutsav.planner.service.BudgetCalculator.CategoryTotal;
import com.anandutsav.planner.service.BudgetCalculator.Line;
import com.anandutsav.planner.web.Dtos.ParticipantStats;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Print-friendly A4 PDFs (OpenPDF). Branding is applied only when the trip or event has branded mode on. */
@Service
public class PdfService {
    private static final Logger log = LoggerFactory.getLogger(PdfService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
    private static final Color INK = new Color(0x1c, 0x24, 0x26), MUTED = new Color(0x5b, 0x66, 0x69), RULE = new Color(0xd9, 0xdf, 0xde),
            SOFT = new Color(0xf2, 0xf5, 0xf4), WARN = new Color(0xa3, 0x1d, 0x24), DEFAULT_BRAND = new Color(0x12, 0x34, 0x3b);

    private final BaseFont unicodeFont;

    public PdfService(@Value("${app.pdf.font-path:${PDF_FONT_PATH:}}") String fontPath) {
        BaseFont f = null;
        if (fontPath != null && !fontPath.isBlank() && new File(fontPath).isFile()) {
            try {
                f = BaseFont.createFont(fontPath, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
                log.info("PDF font: {}", fontPath);
            } catch (Exception e) {
                log.warn("Could not load PDF font {}: {}", fontPath, e.getMessage());
            }
        }
        this.unicodeFont = f;
    }

    // ------------------------------------------------------------------ documents

    public byte[] itinerary(Trip t, BusinessProfile p) {
        Doc d = new Doc(p, t.isBranded(), "Trip Itinerary", t.getName());
        d.facts(tripFacts(t));
        if (t.getDays().isEmpty()) d.para("No itinerary has been generated for this trip yet.", d.body);
        for (TripDay day : t.getDays()) {
            d.h2("Day " + day.getDayNumber() + (day.getDate() != null ? "  |  " + DATE.format(day.getDate()) : "") + (has(day.getTitle()) ? "  |  " + day.getTitle() : ""));
            PdfPTable table = d.table(new float[]{12, 10, 60, 18}, "Time", "Duration", "Activity", "To confirm");
            for (ItineraryActivity a : day.getActivities()) {
                String detail = a.getTitle() + (has(a.getDescription()) ? "\n" + a.getDescription() : "")
                        + (has(a.getTravelTimeFromPrevious()) ? "\nTravel: " + a.getTravelTimeFromPrevious() : "");
                d.row(table, false, nz(a.getStartTime()), a.getDurationMinutes() > 0 ? minutes(a.getDurationMinutes()) : "",
                        detail, a.isNeedsConfirmation() ? (has(a.getConfirmationNote()) ? a.getConfirmationNote() : "Confirm timings") : "");
            }
            d.add(table);
            if (has(day.getMealSuggestions())) d.labelled("Meals", day.getMealSuggestions());
            if (has(day.getAccommodationSuggestion())) d.labelled("Stay", day.getAccommodationSuggestion());
            if (has(day.getTravelNotes())) d.labelled("Notes", day.getTravelNotes());
        }
        d.note(aiNote(t.getAiMode()) + " Timings, opening days and availability are suggestions and must be confirmed before travel.");
        return d.finish();
    }

    public byte[] budget(String kind, String name, Map<String, String> facts, BudgetSummary b, BusinessProfile p, boolean branded, String aiMode) {
        Doc d = new Doc(p, branded, kind, name);
        d.facts(facts);
        d.h2("Cost breakdown");
        PdfPTable table = d.table(new float[]{17, 33, 16, 12, 12, 10}, "Category", "Description", "Basis", "Planned (Rs.)", "Actual (Rs.)", "Status");
        for (Line l : b.lines()) {
            d.row(table, false, label(l.category()), l.description() + (has(l.vendorName()) ? "\nVendor: " + l.vendorName() : ""),
                    basis(l), fmt(l.plannedAmount()), l.actualAmount() == null ? "" : fmt(l.actualAmount()), label(l.status()));
        }
        d.row(table, true, "Subtotal", "", "", fmt(b.subtotal()), fmt(b.actualTotal()), "");
        d.row(table, false, "Contingency", trim(b.contingencyPercent()) + "% of subtotal", "", fmt(b.contingencyAmount()), "", "");
        d.row(table, true, "Total estimated cost", "", "", fmt(b.total()), "", "");
        d.add(table);

        d.h2("Summary");
        Map<String, String> s = new LinkedHashMap<>();
        s.put("Per person (" + b.people() + ")", "Rs. " + fmt(b.perPerson()));
        s.put("Per day (" + b.days() + ")", "Rs. " + fmt(b.perDay()));
        s.put("Advance (" + trim(b.advancePercent()) + "%)", "Rs. " + fmt(b.advanceAmount()));
        s.put("Remaining payment", "Rs. " + fmt(b.remainingAmount()));
        if (b.budgetSet()) {
            s.put("Budget", "Rs. " + fmt(b.budget()));
            s.put("Budget used", trim(b.utilizationPercent()) + "%");
        }
        s.put("Backed by quotations", "Rs. " + fmt(b.verifiedAmount()));
        s.put("Unverified estimates", "Rs. " + fmt(b.unverifiedAmount()));
        d.facts(s);
        if (b.budgetSet() && !b.withinBudget()) d.para("Over budget by Rs. " + fmt(b.overrunAmount()) + ".", d.font(10, Font.BOLD, WARN));
        d.note(aiNote(aiMode) + " Lines marked Estimate are planning figures, not vendor prices. Only lines marked Quoted or Confirmed are backed by a vendor quotation.");
        return d.finish();
    }

    public byte[] participants(Trip t, List<Participant> list, ParticipantStats stats, BusinessProfile p) {
        Doc d = new Doc(p, t.isBranded(), "Participant List", t.getName());
        Map<String, String> f = new LinkedHashMap<>();
        f.put("Participants", String.valueOf(stats.total()));
        f.put("Confirmed", String.valueOf(stats.confirmed()));
        f.put("Pending confirmation", String.valueOf(stats.pending()));
        f.put("Collected", "Rs. " + fmt(stats.collected()));
        f.put("Outstanding", "Rs. " + fmt(stats.outstanding()));
        d.facts(f);
        PdfPTable table = d.table(new float[]{5, 22, 15, 9, 19, 12, 9, 9}, "#", "Name", "Mobile", "Age", "Emergency contact", "Payment", "Due", "Paid");
        int i = 0;
        for (Participant x : list) {
            d.row(table, false, String.valueOf(++i), x.getName() + (has(x.getSpecialRequirements()) ? "\n" + x.getSpecialRequirements() : ""),
                    nz(x.getMobile()), label(x.getAgeGroup()), nz(x.getEmergencyContact()), label(x.getPaymentStatus()),
                    x.getAmountDue() == null ? "" : fmt(x.getAmountDue()), fmt(x.getAmountPaid()));
        }
        d.add(table);
        d.note("Contains personal information. Share only with people who need it for this trip.");
        return d.finish();
    }

    public byte[] packing(Trip t, BusinessProfile p) {
        Doc d = new Doc(p, t.isBranded(), "Packing Checklist", t.getName());
        d.facts(tripFacts(t));
        Map<String, java.util.List<PackingItem>> groups = new LinkedHashMap<>();
        for (PackingItem item : t.getPackingItems()) groups.computeIfAbsent(item.getCategory(), k -> new java.util.ArrayList<>()).add(item);
        if (groups.isEmpty()) d.para("No packing checklist has been generated for this trip yet.", d.body);
        for (var g : groups.entrySet()) {
            d.h2(g.getKey());
            PdfPTable table = d.table(new float[]{6, 44, 50}, "", "Item", "Note");
            for (PackingItem item : g.getValue()) d.row(table, false, item.isPacked() ? "[x]" : "[  ]", item.getName(), nz(item.getNote()));
            d.add(table);
        }
        return d.finish();
    }

    public byte[] quotation(Trip t, BudgetSummary b, BusinessProfile p) {
        Doc d = new Doc(p, t.isBranded(), "Quotation", t.getName());
        d.para("Date: " + DATE.format(LocalDate.now()), d.small);
        d.facts(tripFacts(t));
        d.h2("Price");
        Map<String, String> price = new LinkedHashMap<>();
        price.put("Price per person", "Rs. " + fmt(b.perPerson()));
        price.put("Group size", String.valueOf(b.people()));
        price.put("Total for the group", "Rs. " + fmt(b.total()));
        if (b.advancePercent() > 0) {
            price.put("Advance to confirm (" + trim(b.advancePercent()) + "%)", "Rs. " + fmt(b.advancePerPerson()) + " per person");
            price.put("Balance", "Rs. " + fmt(b.perPerson().subtract(b.advancePerPerson())) + " per person");
        }
        d.facts(price);

        d.h2("What the price covers");
        PdfPTable table = d.table(new float[]{40, 40, 20}, "Category", "Details", "Amount (Rs.)");
        for (CategoryTotal c : b.byCategory()) {
            StringBuilder details = new StringBuilder();
            for (Line l : b.lines()) if (l.category() == c.category()) details.append(details.length() > 0 ? "; " : "").append(l.description());
            d.row(table, false, label(c.category()), details.toString(), fmt(c.planned()));
        }
        if (b.contingencyAmount().signum() > 0) d.row(table, false, "Contingency", trim(b.contingencyPercent()) + "% reserve", fmt(b.contingencyAmount()));
        d.row(table, true, "Total", "", fmt(b.total()));
        d.add(table);

        if (t.isBranded() && has(p.getDefaultTerms())) {
            d.h2("Terms and conditions");
            d.para(p.getDefaultTerms(), d.body);
        }
        BigDecimal subtotal = b.subtotal();
        String basis = subtotal.signum() == 0 ? "No costs have been entered yet."
                : b.unverifiedAmount().signum() == 0 ? "All amounts are backed by vendor quotations or confirmed bookings."
                : "Rs. " + fmt(b.unverifiedAmount()) + " of the Rs. " + fmt(subtotal) + " subtotal is an estimate that has not yet been confirmed with vendors, so the final price may change.";
        d.note(basis + " This document is a quotation, not a booking confirmation.");
        return d.finish();
    }

    public byte[] eventSchedule(Event e, BusinessProfile p) {
        Doc d = new Doc(p, e.isBranded(), "Event Schedule", e.getName());
        d.facts(eventFacts(e));
        if (e.getSchedule().isEmpty()) d.para("No schedule has been generated for this event yet.", d.body);
        else {
            PdfPTable table = d.table(new float[]{12, 12, 76}, "Time", "Duration", "Programme");
            for (EventScheduleItem s : e.getSchedule()) {
                d.row(table, false, nz(s.getStartTime()), minutes(s.getDurationMinutes()), s.getTitle() + (has(s.getDescription()) ? "\n" + s.getDescription() : ""));
            }
            d.add(table);
        }
        if (!e.getChecklist().isEmpty()) {
            d.h2("Checklist");
            PdfPTable table = d.table(new float[]{6, 22, 72}, "", "Area", "Task");
            for (EventTask task : e.getChecklist()) d.row(table, false, task.isDone() ? "[x]" : "[  ]", task.getCategory(), task.getTitle());
            d.add(table);
        }
        d.note(aiNote(e.getAiMode()) + " Timings are a suggested run of show; confirm with the venue and speakers.");
        return d.finish();
    }

    public Map<String, String> tripFacts(Trip t) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("Destination", t.getDestination());
        f.put("Starting from", t.getStartLocation());
        f.put("Departure", DATE.format(t.getDepartureDate()));
        f.put("Return", DATE.format(t.getReturnDate()));
        f.put("Duration", t.getDurationDays() + " day(s) / " + t.getNights() + " night(s)");
        f.put("Group", t.getParticipants() + " people" + (t.getChildren() > 0 ? ", " + t.getChildren() + " children" : "") + (t.getSeniors() > 0 ? ", " + t.getSeniors() + " seniors" : ""));
        if (has(t.getMeetingPoint())) f.put("Meeting point", t.getMeetingPoint());
        return f;
    }

    public Map<String, String> eventFacts(Event e) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("Type", label(e.getEventType()));
        f.put("Date", DATE.format(e.getEventDate()));
        if (has(e.getStartTime())) f.put("Start time", e.getStartTime());
        f.put("Venue", e.getVenue());
        f.put("Expected attendees", String.valueOf(e.getAttendees()));
        f.put("Duration", trim(e.getDurationHours()) + " hour(s)");
        return f;
    }

    // ------------------------------------------------------------------ helpers

    private static String aiNote(String aiMode) {
        if (aiMode == null) return "";
        return AiGateway.MOCK.equals(aiMode) ? "Generated in mock development mode (rule-based template, no destination knowledge)." : "Generated with AI assistance.";
    }

    private static String basis(Line l) {
        if (l.quotedAmount() != null) return "Vendor quotation";
        String unit = "Rs. " + fmt(l.unitAmount());
        return switch (l.basis()) {
            case FIXED -> "Fixed";
            case PER_PERSON -> unit + " per person";
            case PER_DAY -> unit + " per day";
            case PER_PERSON_PER_DAY -> unit + " per person per day";
        };
    }

    static String label(Enum<?> e) {
        if (e == null) return "";
        String s = e.name().replace('_', ' ').toLowerCase();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String minutes(int m) { return m <= 0 ? "" : m < 60 ? m + " min" : (m / 60) + " h" + (m % 60 > 0 ? " " + (m % 60) + " min" : ""); }
    private static String trim(Double v) { return v == null ? "" : v == Math.rint(v) ? String.valueOf(v.longValue()) : String.valueOf(v); }
    private static boolean has(String s) { return s != null && !s.isBlank(); }
    private static String nz(String s) { return s == null ? "" : s; }

    /** One document being built: page setup, brand header, running footer and the small set of blocks we use. */
    private final class Doc {
        final Document document = new Document(PageSize.A4, 40, 40, 44, 50);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final Color brand;
        final Font body, small, bold;

        Doc(BusinessProfile p, boolean branded, String kind, String title) {
            brand = branded ? color(p.getPrimaryColor(), DEFAULT_BRAND) : DEFAULT_BRAND;
            body = font(9.5f, Font.NORMAL, INK);
            small = font(8.5f, Font.NORMAL, MUTED);
            bold = font(9.5f, Font.BOLD, INK);
            String footerText = (branded ? p.getBusinessName() + "  |  " : "") + kind + "  |  " + title;
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new PdfPageEventHelper() {
                @Override
                public void onEndPage(PdfWriter w, Document doc) {
                    PdfContentByte cb = w.getDirectContent();
                    ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, new Phrase(clean(footerText), small), doc.left(), doc.bottom() - 22, 0);
                    ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, new Phrase("Page " + w.getPageNumber(), small), doc.right(), doc.bottom() - 22, 0);
                }
            });
            document.addTitle(clean(kind + " - " + title));
            document.open();

            if (branded) {
                PdfPTable head = new PdfPTable(new float[]{14, 86});
                head.setWidthPercentage(100);
                PdfPCell logoCell = new PdfPCell();
                logoCell.setBorder(Rectangle.NO_BORDER);
                Image logo = logo(p.getLogoDataUrl());
                if (logo != null) {
                    logo.scaleToFit(54, 54);
                    logoCell.addElement(logo);
                }
                head.addCell(logoCell);
                PdfPCell text = new PdfPCell();
                text.setBorder(Rectangle.NO_BORDER);
                text.addElement(new Paragraph(clean(p.getBusinessName()), font(17, Font.BOLD, brand)));
                if (has(p.getTagline())) text.addElement(new Paragraph(clean(p.getTagline()), small));
                StringBuilder contact = new StringBuilder();
                for (String c : new String[]{p.getWebsite(), has(p.getInstagram()) ? "Instagram " + p.getInstagram() : null, p.getPhone(),
                        has(p.getWhatsappNumber()) ? "WhatsApp " + p.getWhatsappNumber() : null, p.getEmail()}) {
                    if (has(c)) contact.append(contact.length() > 0 ? "  |  " : "").append(c);
                }
                if (contact.length() > 0) text.addElement(new Paragraph(clean(contact.toString()), small));
                head.addCell(text);
                head.setSpacingAfter(8);
                add(head);
            }
            Paragraph k = new Paragraph(clean(kind), font(10, Font.BOLD, brand));
            add(k);
            Paragraph h = new Paragraph(clean(title), font(18, Font.BOLD, INK));
            h.setSpacingAfter(8);
            add(h);
        }

        Font font(float size, int style, Color color) {
            return unicodeFont != null ? new Font(unicodeFont, size, style, color) : new Font(Font.HELVETICA, size, style, color);
        }

        /** Without a Unicode font, Helvetica can only draw Latin-1, so map what we can and drop the rest visibly. */
        String clean(String s) {
            if (s == null) return "";
            if (unicodeFont != null) return s.replace("₹", "Rs. ");
            StringBuilder sb = new StringBuilder();
            for (char c : s.replace("₹", "Rs. ").replace("…", "...").replace("–", "-").replace("—", "-").replace("’", "'").replace("“", "\"").replace("”", "\"").toCharArray()) {
                sb.append(c == '\n' || c == '\t' || (c >= 32 && c < 256) ? c : '?');
            }
            return sb.toString();
        }

        void add(Element e) {
            try {
                document.add(e);
            } catch (DocumentException ex) {
                throw new IllegalStateException(ex);
            }
        }

        void h2(String text) {
            Paragraph p = new Paragraph(clean(text), font(11.5f, Font.BOLD, brand));
            p.setSpacingBefore(12);
            p.setSpacingAfter(5);
            p.setKeepTogether(true);
            add(p);
        }

        void para(String text, Font f) {
            Paragraph p = new Paragraph(clean(text), f);
            p.setLeading(f.getSize() * 1.4f);
            p.setSpacingAfter(4);
            add(p);
        }

        void labelled(String label, String text) {
            Paragraph p = new Paragraph();
            p.setLeading(13);
            p.add(new Chunk(label + ": ", bold));
            p.add(new Chunk(clean(text), body));
            p.setSpacingBefore(3);
            add(p);
        }

        void note(String text) {
            PdfPTable t = new PdfPTable(1);
            t.setWidthPercentage(100);
            t.setSpacingBefore(14);
            PdfPCell c = new PdfPCell(new Phrase(clean(text.trim()), small));
            c.setBackgroundColor(SOFT);
            c.setBorderColor(RULE);
            c.setPadding(8);
            c.setLeading(0, 1.35f);
            t.addCell(c);
            add(t);
        }

        void facts(Map<String, String> facts) {
            PdfPTable t = new PdfPTable(new float[]{22, 28, 22, 28});
            t.setWidthPercentage(100);
            t.setSpacingBefore(6);
            t.setSpacingAfter(4);
            for (var e : facts.entrySet()) {
                PdfPCell k = new PdfPCell(new Phrase(clean(e.getKey()), small));
                PdfPCell v = new PdfPCell(new Phrase(clean(e.getValue()), bold));
                for (PdfPCell c : new PdfPCell[]{k, v}) {
                    c.setBorder(Rectangle.BOTTOM);
                    c.setBorderColor(RULE);
                    c.setPaddingTop(4);
                    c.setPaddingBottom(5);
                    t.addCell(c);
                }
            }
            if (facts.size() % 2 == 1) {
                PdfPCell empty = new PdfPCell(new Phrase(""));
                empty.setColspan(2);
                empty.setBorder(Rectangle.BOTTOM);
                empty.setBorderColor(RULE);
                t.addCell(empty);
            }
            add(t);
        }

        PdfPTable table(float[] widths, String... headers) {
            PdfPTable t = new PdfPTable(widths);
            t.setWidthPercentage(100);
            t.setSpacingBefore(9);
            t.setHeaderRows(1);
            Font hf = font(8.5f, Font.BOLD, Color.WHITE);
            for (String h : headers) {
                PdfPCell c = new PdfPCell(new Phrase(clean(h), hf));
                c.setBackgroundColor(brand);
                c.setBorderColor(brand);
                c.setPadding(5);
                t.addCell(c);
            }
            return t;
        }

        void row(PdfPTable t, boolean strong, String... cells) {
            for (String s : cells) {
                PdfPCell c = new PdfPCell(new Phrase(clean(s), strong ? bold : body));
                c.setBorderColor(RULE);
                c.setBorder(Rectangle.BOTTOM);
                c.setPadding(5);
                c.setLeading(0, 1.25f);
                if (strong) c.setBackgroundColor(SOFT);
                t.addCell(c);
            }
        }

        byte[] finish() {
            document.close();
            return out.toByteArray();
        }
    }

    private static Color color(String hex, Color fallback) {
        try {
            return hex == null ? fallback : Color.decode(hex);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static Image logo(String dataUrl) {
        if (dataUrl == null || !dataUrl.startsWith("data:image/")) return null;
        try {
            return Image.getInstance(Base64.getDecoder().decode(dataUrl.substring(dataUrl.indexOf(',') + 1)));
        } catch (Exception e) {
            return null;
        }
    }
}
