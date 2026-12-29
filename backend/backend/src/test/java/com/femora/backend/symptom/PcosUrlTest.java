package com.femora.backend.symptom;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PcosUrlTest {
    @Test void acceptsRootAndLegacyUrls() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/pcos/predict", exchange -> {
            try (exchange) {
                exchange.getRequestBody().readAllBytes();
                byte[] body = """
                    {"pcos_probability":0.25,"model_version":"pcos-lr-v4-candidate","age_in_training_range":true}
                    """.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            String root = "http://127.0.0.1:" + server.getAddress().getPort();
            for (String suffix : new String[]{"", "/", "/pcos", "/pcos/"}) {
                assertEquals(0.25, new PcosMlClient(root + suffix).predict(Map.of()), suffix);
            }
        } finally {
            server.stop(0);
        }
    }
}
