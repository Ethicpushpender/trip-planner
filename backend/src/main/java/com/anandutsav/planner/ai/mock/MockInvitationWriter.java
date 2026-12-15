package com.anandutsav.planner.ai.mock;

import com.anandutsav.planner.ai.model.AiModels.InvitationContext;
import com.anandutsav.planner.common.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Template-based invitation writer for mock mode. Lines are only written for details that were supplied;
 * nothing (contact, price, meeting point) is ever filled in with an invented value.
 */
final class MockInvitationWriter {
    private MockInvitationWriter() {}

    private static final String[] HINDI_MONTHS = {"जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर"};

    /** Label sets: index 0 English, 1 Hindi, 2 Hinglish. */
    private enum L {
        DESTINATION("Destination", "गंतव्य", "Destination"),
        VENUE("Venue", "स्थान", "Venue"),
        FROM("Starting from", "प्रस्थान स्थान", "Kahan se"),
        DEPARTURE("Departure", "प्रस्थान", "Departure"),
        RETURN("Return", "वापसी", "Wapsi"),
        DATE("Date", "दिनांक", "Date"),
        TIME("Time", "समय", "Samay"),
        DURATION("Duration", "अवधि", "Duration"),
        PRICE("Contribution", "सहयोग राशि", "Sahyog rashi"),
        PER_PERSON("per person", "प्रति व्यक्ति", "per person"),
        INCLUSIONS("Inclusions", "शामिल", "Kya shamil hai"),
        EXCLUSIONS("Exclusions", "शामिल नहीं", "Kya shamil nahi"),
        MEETING("Meeting point", "मिलने का स्थान", "Meeting point"),
        REGISTRATION("Registration", "पंजीकरण", "Registration"),
        CONTACT("Contact", "संपर्क", "Sampark"),
        DAYS("days", "दिन", "din"),
        NIGHTS("nights", "रात", "raat"),
        TO("to", "से", "se");

        final String[] text;
        L(String... text) { this.text = text; }
    }

    private static final String[][][] OPENERS = {
            // SHORT
            {{"You are invited to *%s*.", "Join us for *%s*."},
             {"आप सादर आमंत्रित हैं: *%s*", "*%s* में आपका हार्दिक स्वागत है।"},
             {"Aap sabhi saadar aamantrit hain: *%s*", "*%s* ke liye aap sabka swagat hai."}},
            // DETAILED
            {{"We are pleased to invite you to *%s*.", "You and your family are warmly invited to *%s*."},
             {"सादर निमंत्रण: *%s*", "आपको सपरिवार *%s* में सादर आमंत्रित किया जाता है।"},
             {"Saadar nimantran: *%s*", "Aapko parivar sahit *%s* ke liye saadar aamantrit kiya jata hai."}},
            // PROMOTIONAL
            {{"✨ *%s* ✨\nA memorable journey with your own group. Come along with family and friends!", "✨ *%s* ✨\nGood company, a well-planned programme and memories to take home. Join us!"},
             {"✨ *%s* ✨\nअपनों के साथ एक यादगार अनुभव। आइए, साथ चलें!", "✨ *%s* ✨\nपरिवार और मित्रों के साथ आनंद का अवसर। अवश्य पधारें!"},
             {"✨ *%s* ✨\nApno ke saath ek yaadgaar anubhav. Aaiye, saath chalein!", "✨ *%s* ✨\nParivar aur doston ke saath anand ka avsar. Zaroor padhaarein!"}}
    };

    static String write(InvitationContext c) {
        int lang = "HINDI".equals(c.language()) ? 1 : "HINGLISH".equals(c.language()) ? 2 : 0;
        int style = "SHORT".equals(c.style()) ? 0 : "PROMOTIONAL".equals(c.style()) ? 2 : 1;
        boolean event = "EVENT".equals(c.kind());
        boolean compact = style == 0;
        StringBuilder sb = new StringBuilder();

        if (has(c.greeting())) sb.append(c.greeting().trim()).append(" 🙏\n\n");
        if (c.branded() && has(c.businessName())) {
            sb.append("*").append(c.businessName()).append("*");
            if (has(c.tagline())) sb.append(" | ").append(c.tagline());
            sb.append("\n\n");
        }
        String[] openers = OPENERS[style][lang];
        sb.append(String.format(openers[Math.floorMod(c.variant(), openers.length)], c.name())).append("\n\n");

        String start = date(c.startDate(), lang), end = date(c.endDate(), lang);
        if (event) {
            line(sb, "📍", L.VENUE, lang, c.place());
            line(sb, "📅", L.DATE, lang, start);
            line(sb, "🕘", L.TIME, lang, c.startTime());
        } else if (compact) {
            line(sb, "📍", L.DESTINATION, lang, c.place());
            String when = start == null ? null : c.days() > 1 && end != null ? start + " " + L.TO.text[lang] + " " + end : start;
            line(sb, "📅", L.DATE, lang, when);
        } else {
            line(sb, "📍", L.DESTINATION, lang, c.place());
            line(sb, "🚌", L.FROM, lang, c.startLocation());
            line(sb, "📅", L.DEPARTURE, lang, start);
            line(sb, "📅", L.RETURN, lang, end);
            if (c.days() > 0) {
                String duration = c.days() + " " + L.DAYS.text[lang] + (c.nights() > 0 ? " / " + c.nights() + " " + L.NIGHTS.text[lang] : "");
                line(sb, "⏳", L.DURATION, lang, duration);
            }
        }
        if (c.pricePerPerson() != null && c.pricePerPerson() > 0) {
            line(sb, "💰", L.PRICE, lang, "₹" + Money.fmt(BigDecimal.valueOf(c.pricePerPerson())) + " " + L.PER_PERSON.text[lang]);
        }
        if (!compact) {
            list(sb, "✅", L.INCLUSIONS, lang, c.inclusions());
            list(sb, "❌", L.EXCLUSIONS, lang, c.exclusions());
        }
        boolean gap = false;
        if (has(c.meetingPoint()) && !event) { gap = gap(sb, gap); line(sb, "📌", L.MEETING, lang, c.meetingPoint()); }
        if (has(c.registration())) { gap = gap(sb, gap); line(sb, "📝", L.REGISTRATION, lang, c.registration()); }
        if (has(c.contact())) { gap = gap(sb, gap); line(sb, "📞", L.CONTACT, lang, c.contact()); }

        if (c.branded()) {
            StringBuilder sign = new StringBuilder();
            if (has(c.footer())) sign.append(c.footer().trim()).append("\n");
            if (has(c.businessName())) sign.append("— ").append(c.businessName());
            if (has(c.website())) sign.append("\n🌐 ").append(c.website());
            if (has(c.instagram())) sign.append("\n📷 Instagram: ").append(c.instagram());
            if (sign.length() > 0) sb.append("\n").append(sign);
        }
        return sb.toString().trim();
    }

    private static boolean gap(StringBuilder sb, boolean already) {
        if (!already) sb.append("\n");
        return true;
    }

    private static boolean has(String s) { return s != null && !s.isBlank(); }

    private static void line(StringBuilder sb, String emoji, L label, int lang, String value) {
        if (has(value)) sb.append(emoji).append(" *").append(label.text[lang]).append(":* ").append(value.trim()).append("\n");
    }

    private static void list(StringBuilder sb, String emoji, L label, int lang, List<String> values) {
        if (values == null || values.stream().noneMatch(MockInvitationWriter::has)) return;
        sb.append("\n").append(emoji).append(" *").append(label.text[lang]).append(":*\n");
        for (String v : values) if (has(v)) sb.append("• ").append(v.trim()).append("\n");
    }

    private static String date(String iso, int lang) {
        if (!has(iso)) return null;
        try {
            LocalDate d = LocalDate.parse(iso);
            if (lang == 1) return d.getDayOfMonth() + " " + HINDI_MONTHS[d.getMonthValue() - 1] + " " + d.getYear();
            return d.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH));
        } catch (RuntimeException e) {
            return iso;
        }
    }
}
