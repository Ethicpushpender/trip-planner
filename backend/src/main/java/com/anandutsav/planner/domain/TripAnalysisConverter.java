package com.anandutsav.planner.domain;

import com.anandutsav.planner.ai.model.AiModels.TripAnalysis;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class TripAnalysisConverter implements AttributeConverter<TripAnalysis, String> {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String convertToDatabaseColumn(TripAnalysis a) {
        try {
            return a == null ? null : MAPPER.writeValueAsString(a);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public TripAnalysis convertToEntityAttribute(String s) {
        try {
            return s == null || s.isBlank() ? null : MAPPER.readValue(s, TripAnalysis.class);
        } catch (Exception e) {
            return null;
        }
    }
}
