package com.sahtek.simulator;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/** Écrit un rapport en JSON (exploitable). */
public final class ReportWriter {

    private static final ObjectMapper JSON = JsonMapper.builder().findAndAddModules()
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(SerializationFeature.INDENT_OUTPUT).build();

    private ReportWriter() {}

    public static String toJson(Object report) {
        try {
            return JSON.writeValueAsString(report);
        } catch (tools.jackson.core.JacksonException e) {
            throw new IllegalStateException(e);
        }
    }
}
