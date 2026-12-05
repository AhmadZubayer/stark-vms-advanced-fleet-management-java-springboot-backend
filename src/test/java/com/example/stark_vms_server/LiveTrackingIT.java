package com.example.stark_vms_server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.stark_vms_server.config.AuthConfig;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import com.example.stark_vms_server.service.tracking.SimulatorClient;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.config.location=classpath:/application-test.properties",
        "app.auth.admin-email=tracking-admin@example.test",
        "app.auth.admin-password=tracking-test-password"
})
@AutoConfigureMockMvc
@Transactional
class LiveTrackingIT {

    @Autowired private MockMvc mvc;
    @Autowired private JwtEncoder tokens;
    @Autowired private ObjectMapper json;
    @Autowired private VehicleRepository vehicles;
    @MockitoBean private StringRedisTemplate redis;
    @MockitoBean private SimulatorClient simulator;

    @Test
    void allocatesStableTrackerIdsAndExposesSnapshotsAndSseToTheAdmin() throws Exception {
        var vehicle = vehicles.saveAndFlush(new Vehicle(
                "TRACKING-IT", "Test", "Fleet", "Demo", "CAR", "ACTIVE"));
        String admin = token("tracking-admin@example.test");

        mvc.perform(get("/api/tracking/stream")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tracking/live").header(HttpHeaders.AUTHORIZATION, token("member@example.test")))
                .andExpect(status().isForbidden());

        String firstStart = mvc.perform(post("/api/tracking/start").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var ids = json.readTree(firstStart).path("trackerIds");
        assertThat(ids.size()).isEqualTo(1);
        long trackerId = ids.get(0).asLong();
        mvc.perform(post("/api/tracking/start").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.trackerIds[0]").value(trackerId));
        verify(simulator, atLeastOnce()).start(List.of(trackerId), 60);

        when(redis.getStringSerializer()).thenReturn(StringRedisSerializer.UTF_8);
        when(redis.executePipelined(any(RedisCallback.class))).thenReturn(List.of(
                Map.of("ts", Long.toString(Instant.now().getEpochSecond()), "lat", "23.75",
                        "lng", "90.4", "speed", "16", "heading", "90"),
                Map.of("runtime", "180", "idle", "20")));

        mvc.perform(get("/api/tracking/live").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trackerId").value(trackerId))
                .andExpect(jsonPath("$[0].vehicleId").value(vehicle.getId()))
                .andExpect(jsonPath("$[0].online").value(true))
                .andExpect(jsonPath("$[0].movingTodaySeconds").value(160));

        var stream = mvc.perform(get("/api/tracking/stream")
                        .accept(MediaType.TEXT_EVENT_STREAM).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(request().asyncStarted())
                .andExpect(header().string("X-Accel-Buffering", "no"))
                .andReturn();
        try {
            assertThat(stream.getResponse().getContentAsString())
                    .contains("event:positions", "TRACKING-IT");
        } finally {
            stream.getRequest().getAsyncContext().complete();
        }

        mvc.perform(post("/api/tracking/stop").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isNoContent());
        verify(simulator).stop();
    }

    private String token(String subject) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(AuthConfig.JWT_ISSUER).subject(subject)
                .audience(List.of(AuthConfig.JWT_AUDIENCE)).issuedAt(now).expiresAt(now.plusSeconds(60))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return "Bearer " + tokens.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
