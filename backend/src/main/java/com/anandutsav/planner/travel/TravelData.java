package com.anandutsav.planner.travel;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** External travel-data integration. Anything it returns is stored with its source so the UI can label it. */
@Configuration
public class TravelData {
    private static final Logger log = LoggerFactory.getLogger(TravelData.class);

    public record RouteInfo(double distanceKm, int durationMinutes, String source) {}

    public interface TravelDataProvider {
        /** One-way road route between two place names, or empty when unknown or the provider is unavailable. */
        Optional<RouteInfo> route(String from, String to);
    }

    @Bean
    public TravelDataProvider travelDataProvider(@Value("${app.travel.provider:none}") String provider) {
        if ("osrm".equalsIgnoreCase(provider)) {
            log.info("Travel data provider: OpenStreetMap Nominatim + OSRM (public demo servers)");
            return new OsrmProvider();
        }
        log.info("Travel data provider: none (distances come from the organizer's input only)");
        return (from, to) -> Optional.empty();
    }

    /** Geocodes with Nominatim and routes with the OSRM demo server. Both are free, rate-limited public services. */
    static class OsrmProvider implements TravelDataProvider {
        private final RestClient http;

        OsrmProvider() {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofSeconds(5));
            factory.setReadTimeout(Duration.ofSeconds(10));
            this.http = RestClient.builder().requestFactory(factory).defaultHeader("User-Agent", "group-trip-planner/1.0").build();
        }

        @Override
        public Optional<RouteInfo> route(String from, String to) {
            try {
                double[] a = geocode(from), b = geocode(to);
                if (a == null || b == null) return Optional.empty();
                String url = "https://router.project-osrm.org/route/v1/driving/" + a[1] + "," + a[0] + ";" + b[1] + "," + b[0] + "?overview=false";
                JsonNode route = http.get().uri(url).retrieve().body(JsonNode.class);
                if (route == null || !route.path("routes").isArray() || route.path("routes").isEmpty()) return Optional.empty();
                JsonNode r = route.path("routes").get(0);
                double km = Math.round(r.path("distance").asDouble() / 100.0) / 10.0;
                int minutes = (int) Math.round(r.path("duration").asDouble() / 60.0);
                if (km <= 0) return Optional.empty();
                return Optional.of(new RouteInfo(km, minutes, "OpenStreetMap / OSRM"));
            } catch (RuntimeException e) {
                log.warn("Travel data lookup failed for {} -> {}: {}", from, to, e.getMessage());
                return Optional.empty();
            }
        }

        private double[] geocode(String place) {
            String url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=in&q=" + URLEncoder.encode(place, StandardCharsets.UTF_8);
            JsonNode result = http.get().uri(java.net.URI.create(url)).retrieve().body(JsonNode.class);
            if (result == null || !result.isArray() || result.isEmpty()) return null;
            return new double[]{result.get(0).path("lat").asDouble(), result.get(0).path("lon").asDouble()};
        }
    }
}
