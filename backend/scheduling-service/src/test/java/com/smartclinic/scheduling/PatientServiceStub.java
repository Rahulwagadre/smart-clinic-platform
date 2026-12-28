package com.smartclinic.scheduling;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Stands in for the patient service. It knows no patient until a test adds one. */
class PatientServiceStub {

    private final Map<String, String> patients = new ConcurrentHashMap<>();
    private final HttpServer server;
    final AtomicInteger calls = new AtomicInteger();
    volatile String lastToken;
    volatile int status = 200;
    volatile long delayMillis;

    PatientServiceStub() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newCachedThreadPool(Thread.ofPlatform().daemon().factory()));
        server.createContext("/api/v1/patients/", this::answer);
        server.start();
    }

    String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    void reset() {
        patients.clear();
        calls.set(0);
        status = 200;
        delayMillis = 0;
    }

    String add(String name) {
        String id = UUID.randomUUID().toString();
        patients.put(id, """
                {"id": "%s", "name": "%s", "phone": "9000000002", "allergies": "Peanuts"}
                """.formatted(id, name));
        return id;
    }

    private void answer(HttpExchange exchange) throws IOException {
        calls.incrementAndGet();
        lastToken = exchange.getRequestHeaders().getFirst("Authorization");
        try {
            Thread.sleep(delayMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        String path = exchange.getRequestURI().getPath();
        String patient = patients.get(path.substring(path.lastIndexOf('/') + 1));
        byte[] body = (patient == null ? "{}" : patient).getBytes();
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status != 200 ? status : patient == null ? 404 : 200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}
