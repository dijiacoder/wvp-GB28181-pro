package com.genersoft.iot.vmp.streamProxy.service.impl;

import com.genersoft.iot.vmp.utils.SikongApiUtils;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

class SikongClientFactoryTest {
    private final List<String> requests = new CopyOnWriteArrayList<>();
    private HttpServer server;
    private String url;
    private int logins;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/manage/api/v1/", exchange -> {
            String path = exchange.getRequestURI().getPath().substring("/manage/api/v1/".length());
            String token = exchange.getRequestHeaders().getFirst("x-auth-token");
            requests.add(exchange.getRequestMethod() + " " + path + " " + token);
            String response;
            if ("account-auth".equals(path)) {
                response = "{\"code\":0,\"data\":{\"redirect_url\":\"/?token=t" + (++logins) + "\"}}";
            } else {
                response = "t1".equals(token) || path.endsWith("/denied") ? "{\"code\":200401}" : "{\"code\":0}";
            }
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (java.io.OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private SikongApiUtils client(String... properties) throws IOException {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            TestPropertyValues.of("fh2-gateway.url=" + url, "fh2-gateway.organization-key=gw",
                    "sikong.base-url=").and(properties).applyTo(context);
            context.register(SikongClientFactory.class);
            context.refresh();
            return context.getBean(SikongClientFactory.class).create();
        }
    }

    @Test
    void gatewayOmitsTokenAndNeverLogsIn() throws IOException {
        SikongApiUtils api = client();
        api.listLiveStreamConverters();
        api.setLiveStreamConverterEnabled("id", true);
        assertThrows(IOException.class, () -> api.setLiveStreamConverterEnabled("denied", false));
        assertEquals(Arrays.asList("GET organizations/gw/c2c/live-sync/list null",
                "PUT organizations/gw/c2c/live-sync/id null",
                "PUT organizations/gw/c2c/live-sync/denied null"), requests);
    }

    @Test
    void legacyConfigurationTakesPriorityAndRefreshesExpiredToken() throws IOException {
        SikongApiUtils api = client("sikong.base-url=" + url, "sikong.username=user",
                "sikong.password=test", "sikong.organization-key=legacy");
        api.listLiveStreamConverters();
        api.setLiveStreamConverterEnabled("id", false);
        assertEquals(Arrays.asList("GET account-auth null", "GET organizations/legacy/c2c/live-sync/list t1",
                "GET account-auth null", "GET organizations/legacy/c2c/live-sync/list t2",
                "PUT organizations/legacy/c2c/live-sync/id t2"), requests);
    }
}
