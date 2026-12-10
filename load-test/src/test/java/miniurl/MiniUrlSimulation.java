package miniurl;

import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;

import java.time.Duration;
import java.time.Instant;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

/**
 * Each virtual user creates one short URL (POST) and then resolves it several times (GET),
 * giving a read-heavy mix of roughly 1 write : READS_PER_USER reads.
 *
 * Tunable through env vars: BASE_URL, USERS_PER_SEC, DURATION_SEC, RAMP_SEC, READS_PER_USER.
 */
public class MiniUrlSimulation extends Simulation {

    private static String env(String key, String def) {
        String v = System.getenv(key);
        return v == null || v.isBlank() ? def : v;
    }

    private static final String BASE_URL = env("BASE_URL", "http://localhost:8080");
    private static final double USERS_PER_SEC = Double.parseDouble(env("USERS_PER_SEC", "50"));
    private static final int DURATION_SEC = Integer.parseInt(env("DURATION_SEC", "60"));
    private static final int RAMP_SEC = Integer.parseInt(env("RAMP_SEC", "10"));
    private static final int READS_PER_USER = Integer.parseInt(env("READS_PER_USER", "10"));

    private final HttpProtocolBuilder httpProtocol = http
            .baseUrl(BASE_URL)
            .acceptHeader("application/json")
            .contentTypeHeader("application/json")
            // never follow the 302 to the real target; we measure the shortener only
            .disableFollowRedirect();

    private final ScenarioBuilder createAndResolve = scenario("create-and-resolve")
            .exec(session -> session.set("expiry", Instant.now().plus(Duration.ofDays(1)).toString()))
            .exec(http("POST /shorten")
                    .post("/shorten")
                    .body(StringBody("{\"redirectUrl\":\"https://example.com/#{randomUuid()}\",\"expiry_at\":\"#{expiry}\"}"))
                    .check(status().is(201))
                    .check(jsonPath("$.shortCode").saveAs("code")))
            .repeat(READS_PER_USER).on(
                    exec(http("GET /{code}")
                            .get("/#{code}")
                            // 302 in default profile, 200 in eval profile
                            .check(status().in(200, 302))));

    {
        setUp(createAndResolve.injectOpen(
                rampUsersPerSec(1).to(USERS_PER_SEC).during(RAMP_SEC),
                constantUsersPerSec(USERS_PER_SEC).during(DURATION_SEC)))
                .protocols(httpProtocol)
                .assertions(global().failedRequests().percent().lt(1.0));
    }
}
