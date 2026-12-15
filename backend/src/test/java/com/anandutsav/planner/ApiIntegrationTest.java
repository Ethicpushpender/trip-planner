package com.anandutsav.planner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** End-to-end tests through the real HTTP layer, security filter, services and an in-memory database (mock AI mode). */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:plannertest;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.ai.provider=mock",
        "app.travel.provider=none",
        "app.jwt.secret=test-secret-test-secret-test-secret-123456"})
@AutoConfigureMockMvc
class ApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    private static int counter;
    private String token;

    private static final String TRIP = """
            {"name":"Vrindavan Yatra","destination":"Vrindavan","startLocation":"Delhi","tripType":"SPIRITUAL_TOUR",
             "departureDate":"2027-01-16","returnDate":"2027-01-17","participants":25,"children":2,"seniors":5,
             "perPersonBudget":2500,"budgetTier":"BUDGET","transportModes":["BUS","TEMPO_TRAVELLER"],
             "accommodationType":"ASHRAM_DHARAMSHALA","foodPreference":"VEGETARIAN","pace":"MODERATE",
             "specialRequirements":["ELDERLY_FRIENDLY","SPIRITUAL_ACTIVITIES"],"distanceKm":160,"branded":true}""";

    @BeforeEach
    void signUp() throws Exception {
        token = register("organizer" + (++counter) + "@example.com");
    }

    private String register(String email) throws Exception {
        String body = "{\"name\":\"Test Organizer\",\"email\":\"" + email + "\",\"password\":\"correct-horse-9\"}";
        MvcResult r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated()).andReturn();
        return json(r).get("token").asText();
    }

    private JsonNode json(MvcResult r) throws Exception {
        return mapper.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode call(MockHttpServletRequestBuilder b, int expectedStatus) throws Exception {
        MvcResult r = mvc.perform(auth(b)).andExpect(status().is(expectedStatus)).andReturn();
        String text = r.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return text.isEmpty() ? null : mapper.readTree(text);
    }

    private long createTrip() throws Exception {
        return call(post("/api/trips").content(TRIP), 201).get("id").asLong();
    }

    @Test
    void apiRequiresAuthenticationAndValidCredentials() throws Exception {
        mvc.perform(get("/api/trips")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/trips").header("Authorization", "Bearer not-a-token")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/health")).andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"organizer" + counter + "@example.com\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"organizer" + counter + "@example.com\",\"password\":\"correct-horse-9\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\",\"email\":\"bad\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.password").exists()).andExpect(jsonPath("$.fields.email").exists());
    }

    @Test
    void tripValidation() throws Exception {
        JsonNode e = call(post("/api/trips").content(TRIP.replace("\"returnDate\":\"2027-01-17\"", "\"returnDate\":\"2027-01-10\"")), 400);
        assertThat(e.get("message").asText()).contains("Return date");
        call(post("/api/trips").content(TRIP.replace("\"participants\":25", "\"participants\":0")), 400);
        call(post("/api/trips").content(TRIP.replace("\"seniors\":5", "\"seniors\":50")), 400);
        call(post("/api/trips").content(TRIP.replace("SPIRITUAL_TOUR", "MOON_LANDING")), 400);
    }

    @Test
    void fullTripJourney() throws Exception {
        long id = createTrip();
        JsonNode created = call(get("/api/trips/" + id), 200);
        assertThat(created.get("durationDays").asInt()).isEqualTo(2);
        assertThat(created.get("effectiveBudget").asDouble()).isEqualTo(62500);
        assertThat(created.get("status").asText()).isEqualTo("DRAFT");
        assertThat(created.get("distanceSource").asText()).isEqualTo("Entered by organizer");

        // AI generation (mock mode) fills every section.
        JsonNode trip = call(post("/api/trips/" + id + "/generate"), 200);
        assertThat(trip.get("aiMode").asText()).isEqualTo("MOCK");
        assertThat(trip.get("status").asText()).isEqualTo("PLANNED");
        assertThat(trip.get("days")).hasSize(2);
        assertThat(trip.get("days").get(0).get("date").asText()).isEqualTo("2027-01-16");
        assertThat(trip.get("days").get(0).get("activities").size()).isGreaterThan(4);
        assertThat(trip.get("analysis").get("needsConfirmation").size()).isGreaterThan(2);
        assertThat(trip.get("transports").size()).isGreaterThanOrEqualTo(2);
        assertThat(trip.get("accommodations").size()).isGreaterThanOrEqualTo(1);
        assertThat(trip.get("packingItems").size()).isGreaterThan(15);
        assertThat(trip.get("expenses").size()).isGreaterThanOrEqualTo(6);

        // Budget: everything is an unverified estimate until a quotation is entered.
        JsonNode budget = call(get("/api/trips/" + id + "/budget"), 200);
        double total = budget.get("total").asDouble();
        assertThat(total).isPositive();
        assertThat(budget.get("verifiedAmount").asDouble()).isZero();
        assertThat(budget.get("budget").asDouble()).isEqualTo(62500);
        assertThat(budget.get("perPerson").asDouble()).isEqualTo(Math.round(total / 25 * 100) / 100.0);

        // Manual edit of one amount recalculates the total.
        JsonNode food = null;
        for (JsonNode l : budget.get("lines")) if (l.get("category").asText().equals("FOOD")) food = l;
        assertThat(food).isNotNull();
        double oldFood = food.get("plannedAmount").asDouble();
        JsonNode afterEdit = call(put("/api/trips/" + id + "/expenses/" + food.get("id").asLong())
                .content("{\"category\":\"FOOD\",\"description\":\"Meals\",\"basis\":\"PER_PERSON_PER_DAY\",\"unitAmount\":400}"), 200);
        assertThat(afterEdit.get("subtotal").asDouble()).isEqualTo(budget.get("subtotal").asDouble() - oldFood + 400 * 25 * 2);

        // A vendor quotation replaces the estimate and is reported as verified.
        long vendorId = call(post("/api/vendors").content("{\"name\":\"Shree Travels\",\"category\":\"Transport\"}"), 201).get("id").asLong();
        JsonNode quoted = call(post("/api/trips/" + id + "/expenses")
                .content("{\"category\":\"GUIDE\",\"description\":\"Local guide\",\"basis\":\"FIXED\",\"unitAmount\":2000,\"quotedAmount\":2600,\"vendorId\":" + vendorId + "}"), 200);
        assertThat(quoted.get("verifiedAmount").asDouble()).isEqualTo(2600);
        JsonNode last = quoted.get("lines").get(quoted.get("lines").size() - 1);
        assertThat(last.get("status").asText()).isEqualTo("QUOTED");
        assertThat(last.get("vendorName").asText()).isEqualTo("Shree Travels");

        // Changing the group size recalculates per-person lines and the per-person-based budget.
        double before = quoted.get("subtotal").asDouble();
        call(put("/api/trips/" + id).content(TRIP.replace("\"participants\":25", "\"participants\":30")), 200);
        JsonNode resized = call(get("/api/trips/" + id + "/budget"), 200);
        assertThat(resized.get("people").asInt()).isEqualTo(30);
        assertThat(resized.get("subtotal").asDouble()).isGreaterThan(before);
        assertThat(resized.get("budget").asDouble()).isEqualTo(75000);

        // Regenerating the budget keeps the organizer's quotation.
        JsonNode regenerated = call(post("/api/trips/" + id + "/generate").content("{\"sections\":[\"BUDGET\"]}"), 200);
        assertThat(regenerated.get("expenses").toString()).contains("Local guide");
        assertThat(regenerated.get("days")).hasSize(2);

        // Packing: tick, add custom, delete.
        long itemId = trip.get("packingItems").get(0).get("id").asLong();
        call(put("/api/trips/" + id + "/packing/" + itemId).content("{\"category\":\"Essential Items\",\"name\":\"Identity proof (original)\",\"packed\":true}"), 200);
        long custom = call(post("/api/trips/" + id + "/packing").content("{\"category\":\"Essential Items\",\"name\":\"Umbrella\",\"packed\":false}"), 200).get("id").asLong();
        call(delete("/api/trips/" + id + "/packing/" + custom), 204);
        JsonNode reloaded = call(get("/api/trips/" + id), 200);
        assertThat(reloaded.get("packingItems").get(0).get("packed").asBoolean()).isTrue();
        assertThat(reloaded.get("packingItems").toString()).doesNotContain("Umbrella");

        // Itinerary editing.
        JsonNode edited = call(put("/api/trips/" + id + "/itinerary").content("""
                {"days":[{"title":"Day one","location":"Mathura","activities":[
                  {"timeOfDay":"MORNING","startTime":"06:00","durationMinutes":30,"title":"Depart","type":"TRAVEL","needsConfirmation":false}]}]}"""), 200);
        assertThat(edited.get("days")).hasSize(1);
        assertThat(edited.get("days").get(0).get("location").asText()).isEqualTo("Mathura");

        // Duplicate, list, delete.
        long copyId = call(post("/api/trips/" + id + "/duplicate"), 201).get("id").asLong();
        JsonNode copy = call(get("/api/trips/" + copyId), 200);
        assertThat(copy.get("name").asText()).isEqualTo("Copy of Vrindavan Yatra");
        assertThat(copy.get("expenses").size()).isEqualTo(regenerated.get("expenses").size());
        assertThat(copy.get("participantList")).isEmpty();
        assertThat(call(get("/api/trips"), 200)).hasSize(2);
        call(delete("/api/trips/" + copyId), 204);
        call(get("/api/trips/" + copyId), 404);

        JsonNode dashboard = call(get("/api/dashboard"), 200);
        assertThat(dashboard.get("totalTrips").asInt()).isEqualTo(1);
        assertThat(dashboard.get("upcomingTrips").asInt()).isEqualTo(1);
        assertThat(dashboard.get("totalParticipants").asInt()).isEqualTo(30);
    }

    @Test
    void participantsPaymentsAndCsv() throws Exception {
        long id = createTrip();
        JsonNode p = call(post("/api/trips/" + id + "/participants")
                .content("{\"name\":\"Radha Sharma\",\"mobile\":\"+91 98765 43210\",\"ageGroup\":\"SENIOR\",\"emergencyContact\":\"Mohan 9000000000\",\"confirmed\":false}"), 201);
        long pid = p.get("id").asLong();
        assertThat(p.get("amountDue").asDouble()).isEqualTo(2500);
        assertThat(p.get("paymentStatus").asText()).isEqualTo("PENDING");
        call(post("/api/trips/" + id + "/participants").content("{\"name\":\"=cmd|' /C calc'!A0\",\"confirmed\":false}"), 201);
        call(post("/api/trips/" + id + "/participants").content("{\"name\":\"\",\"confirmed\":false}"), 400);
        call(post("/api/trips/" + id + "/participants").content("{\"name\":\"Bad Phone\",\"mobile\":\"call me\",\"confirmed\":false}"), 400);

        JsonNode advance = call(post("/api/trips/" + id + "/participants/" + pid + "/payments").content("{\"amount\":1000,\"method\":\"UPI\"}"), 200);
        assertThat(advance.get("paymentStatus").asText()).isEqualTo("ADVANCE_PAID");
        assertThat(advance.get("confirmed").asBoolean()).isTrue();
        JsonNode full = call(post("/api/trips/" + id + "/participants/" + pid + "/payments").content("{\"amount\":1500,\"method\":\"Cash\"}"), 200);
        assertThat(full.get("paymentStatus").asText()).isEqualTo("FULLY_PAID");
        assertThat(full.get("amountPaid").asDouble()).isEqualTo(2500);

        JsonNode list = call(get("/api/trips/" + id + "/participants"), 200);
        assertThat(list.get("stats").get("total").asInt()).isEqualTo(2);
        assertThat(list.get("stats").get("confirmed").asInt()).isEqualTo(1);
        assertThat(list.get("stats").get("pending").asInt()).isEqualTo(1);
        assertThat(list.get("stats").get("collected").asDouble()).isEqualTo(2500);
        assertThat(list.get("stats").get("outstanding").asDouble()).isEqualTo(2500);

        JsonNode refunded = call(post("/api/trips/" + id + "/participants/" + pid + "/payments").content("{\"amount\":2500,\"type\":\"REFUND\"}"), 200);
        assertThat(refunded.get("paymentStatus").asText()).isEqualTo("REFUNDED");

        MvcResult csv = mvc.perform(auth(get("/api/trips/" + id + "/participants.csv"))).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("vrindavan-yatra-participants.csv"))).andReturn();
        String text = csv.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(text).contains("Name,Mobile,Email", "\"Radha Sharma\",\"+91 98765 43210\"", "REFUNDED");
        assertThat(text).contains("\"'=cmd|' /C calc'!A0\"");

        assertThat(call(get("/api/participants"), 200).get("participants")).hasSize(2);
    }

    @Test
    void invitationsInThreeLanguagesWithBranding() throws Exception {
        long id = createTrip();
        String request = "{\"style\":\"%s\",\"language\":\"%s\",\"branded\":%s,\"greeting\":\"Radhe Radhe\",\"inclusions\":[\"Bus\",\"Stay\"],\"registration\":\"Reply YES\",\"variant\":0}";
        JsonNode english = call(post("/api/trips/" + id + "/invitations").content(request.formatted("DETAILED", "ENGLISH", true)), 201);
        assertThat(english.get("message").asText()).startsWith("Radhe Radhe").contains("AnandUtsav", "Travel and Event Planner", "Vrindavan", "₹2,500", "anandutsav.in");
        // No contact number exists in the profile, so none may appear.
        assertThat(english.get("message").asText()).doesNotContain("Contact");
        JsonNode hindi = call(post("/api/trips/" + id + "/invitations").content(request.formatted("SHORT", "HINDI", false)), 201);
        assertThat(hindi.get("message").asText()).contains("गंतव्य").doesNotContain("AnandUtsav");
        call(post("/api/trips/" + id + "/invitations").content(request.formatted("PROMOTIONAL", "HINGLISH", true)), 201);

        long invId = english.get("id").asLong();
        JsonNode edited = call(put("/api/trips/" + id + "/invitations/" + invId).content("{\"message\":\"Edited by hand\"}"), 200);
        assertThat(edited.get("edited").asBoolean()).isTrue();
        JsonNode trip = call(get("/api/trips/" + id), 200);
        assertThat(trip.get("invitations")).hasSize(3);
        assertThat(trip.get("invitations").toString()).contains("Edited by hand");
        call(delete("/api/trips/" + id + "/invitations/" + invId), 204);
        assertThat(call(get("/api/trips/" + id), 200).get("invitations")).hasSize(2);
    }

    @Test
    void pdfExports() throws Exception {
        long id = createTrip();
        call(post("/api/trips/" + id + "/generate"), 200);
        call(post("/api/trips/" + id + "/participants").content("{\"name\":\"राधा शर्मा\",\"confirmed\":true}"), 201);
        for (String type : new String[]{"itinerary", "budget", "participants", "packing", "quotation"}) {
            MvcResult r = mvc.perform(auth(get("/api/trips/" + id + "/export/" + type + ".pdf"))).andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_PDF)).andReturn();
            byte[] bytes = r.getResponse().getContentAsByteArray();
            assertThat(new String(bytes, 0, 5, StandardCharsets.ISO_8859_1)).as(type).isEqualTo("%PDF-");
            assertThat(bytes.length).as(type).isGreaterThan(1500);
        }
        call(get("/api/trips/" + id + "/export/secrets.pdf"), 404);
    }

    @Test
    void eventPlannerJourney() throws Exception {
        long id = call(post("/api/events").content("""
                {"name":"Kirtan Sandhya","eventType":"SPIRITUAL_GATHERING","eventDate":"2027-02-14","startTime":"17:00",
                 "venue":"Community Hall, Dwarka","attendees":150,"durationHours":4,"budget":100000,"branded":true}"""), 201).get("id").asLong();
        call(post("/api/events").content("{\"name\":\"X\",\"eventType\":\"SEMINAR\",\"eventDate\":\"2027-02-14\",\"startTime\":\"5pm\",\"venue\":\"Hall\",\"attendees\":10,\"durationHours\":2}"), 400);

        JsonNode event = call(post("/api/events/" + id + "/generate"), 200);
        assertThat(event.get("schedule").size()).isGreaterThanOrEqualTo(6);
        assertThat(event.get("schedule").get(0).get("startTime").asText()).isEqualTo("17:00");
        assertThat(event.get("expenses")).hasSize(8);
        assertThat(event.get("checklist").size()).isGreaterThanOrEqualTo(7);

        JsonNode budget = call(get("/api/events/" + id + "/budget"), 200);
        assertThat(budget.get("subtotal").asDouble()).isEqualTo(100000);
        long taskId = event.get("checklist").get(0).get("id").asLong();
        JsonNode task = call(put("/api/events/" + id + "/tasks/" + taskId).content("{\"category\":\"Venue\",\"title\":\"Venue booked\",\"done\":true}"), 200);
        assertThat(task.get("done").asBoolean()).isTrue();

        String invite = "{\"style\":\"DETAILED\",\"language\":\"%s\",\"branded\":true,\"greeting\":\"Hare Krishna\",\"variant\":0}";
        assertThat(call(post("/api/events/" + id + "/invitations").content(invite.formatted("HINDI")), 201).get("message").asText()).contains("स्थान", "Community Hall, Dwarka", "17:00");
        assertThat(call(post("/api/events/" + id + "/invitations").content(invite.formatted("ENGLISH")), 201).get("message").asText()).contains("Venue", "Sun, 14 Feb 2027");

        for (String type : new String[]{"schedule", "budget"}) {
            byte[] bytes = mvc.perform(auth(get("/api/events/" + id + "/export/" + type + ".pdf"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
            assertThat(new String(bytes, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        }
        assertThat(call(get("/api/dashboard"), 200).get("upcomingEvents")).hasSize(1);
    }

    @Test
    void usersCannotSeeOrChangeEachOthersData() throws Exception {
        long id = createTrip();
        long pid = call(post("/api/trips/" + id + "/participants").content("{\"name\":\"Private Person\",\"mobile\":\"9876543210\",\"confirmed\":true}"), 201).get("id").asLong();
        String owner = token;

        token = register("intruder" + counter + "@example.com");
        call(get("/api/trips/" + id), 404);
        call(put("/api/trips/" + id).content(TRIP), 404);
        call(delete("/api/trips/" + id), 404);
        call(post("/api/trips/" + id + "/generate"), 404);
        call(get("/api/trips/" + id + "/participants"), 404);
        call(get("/api/trips/" + id + "/participants.csv"), 404);
        call(get("/api/trips/" + id + "/export/participants.pdf"), 404);
        call(post("/api/trips/" + id + "/participants/" + pid + "/payments").content("{\"amount\":1}"), 404);
        assertThat(call(get("/api/trips"), 200)).isEmpty();
        assertThat(call(get("/api/participants"), 200).get("participants")).isEmpty();

        token = owner;
        assertThat(call(get("/api/trips/" + id), 200).get("participantList")).hasSize(1);
    }

    @Test
    void businessProfileStartsAsAnandUtsavPresetAndIsEditable() throws Exception {
        JsonNode p = call(get("/api/profile"), 200);
        assertThat(p.get("businessName").asText()).isEqualTo("AnandUtsav");
        assertThat(p.get("website").asText()).isEqualTo("https://anandutsav.in");
        assertThat(p.get("instagram").asText()).isEqualTo("@anandutsav.official");
        assertThat(p.has("whatsappNumber")).isFalse();
        assertThat(p.has("defaultTerms")).isFalse();

        String update = """
                {"businessName":"Yatra Mitra","tagline":"Group tours","services":["Tours"],"website":"https://example.org","instagram":"@yatra",
                 "whatsappNumber":"+919812345678","primaryColor":"#224466","accentColor":"#ffaa00","defaultTerms":"Advance is non-refundable.",
                 "defaultGreeting":"Jai Shri Krishna","defaultAdvancePercent":40,"defaultContingencyPercent":5}""";
        assertThat(call(put("/api/profile").content(update), 200).get("businessName").asText()).isEqualTo("Yatra Mitra");
        call(put("/api/profile").content(update.replace("#224466", "blue")), 400);

        // New trips pick up the profile defaults; branded invitations use the profile's own WhatsApp number.
        long id = createTrip();
        JsonNode budget = call(get("/api/trips/" + id + "/budget"), 200);
        assertThat(budget.get("advancePercent").asDouble()).isEqualTo(40);
        assertThat(budget.get("contingencyPercent").asDouble()).isEqualTo(5);
        JsonNode inv = call(post("/api/trips/" + id + "/invitations").content("{\"style\":\"DETAILED\",\"language\":\"ENGLISH\",\"branded\":true,\"variant\":0}"), 201);
        assertThat(inv.get("message").asText()).contains("Yatra Mitra", "+919812345678");

        assertThat(call(post("/api/profile/reset"), 200).get("businessName").asText()).isEqualTo("AnandUtsav");
        assertThat(call(get("/api/ai/status"), 200).get("mode").asText()).isEqualTo("MOCK");
        assertThat(call(get("/api/templates"), 200).get("trips").size()).isGreaterThan(3);
    }
}
