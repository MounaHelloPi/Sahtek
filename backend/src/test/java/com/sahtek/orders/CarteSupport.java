package com.sahtek.orders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sahtek.access.Sessions;
import java.time.Clock;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/** Aide de test : règle à la main la disponibilité d'une portion cuite, comme le fait le catalogue du backoffice. */
public final class CarteSupport {

    private CarteSupport() {}

    public static void setAvailable(MockMvc mvc, Clock clock, String portionId, boolean available) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        var session = Sessions.operateur(clock);
        String body = mvc.perform(get("/api/carte/cuites").session(session)).andReturn().getResponse().getContentAsString();
        JsonNode carte = mapper.readTree(body);
        for (JsonNode item : carte.get("items")) {
            if (item.get("id").asText().equals(portionId)) {
                ((ObjectNode) item).put("available", available);
            }
        }
        mvc.perform(put("/api/carte/cuites").session(session).contentType(MediaType.APPLICATION_JSON)
                .content("{\"carte\":" + carte + "}")).andExpect(status().isOk());
    }
}
