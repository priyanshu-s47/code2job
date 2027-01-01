package com.code2job.code2job.learn;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RunControllerTest {

    private final JsonMapper json = new JsonMapper();

    @Test
    void publicClassesCompileUnderAnyFileName() {
        assertEquals("class Main {\n    public static void main(String[] a) {}\n}\nfinal class B {}",
                RunController.withoutPublicClasses("public class Main {\n    public static void main(String[] a) {}\n}\npublic final class B {}"));
    }

    @Test
    void resultsAreTurnedIntoPlainWords() {
        var fine = RunController.result(json.readTree("{\"status\": \"0\", \"signal\": \"\", \"program_output\": \"Hi\\n\"}"));
        assertTrue(fine.ok());
        assertEquals("Hi\n", fine.output());

        var broken = RunController.result(json.readTree("{\"status\": \"1\", \"compiler_error\": \"prog.java:1: error\"}"));
        assertFalse(broken.ok());
        assertEquals("prog.java:1: error", broken.error());

        var endless = RunController.result(json.readTree("{\"status\": \"137\", \"signal\": \"\"}"));
        assertTrue(endless.error().contains("loop that never ends"));
    }

    /** A pretend compiler: it runs one program, then says it is tired. */
    @Test
    void sameProgramIsRunOnceAndABusyCompilerIsLeftToTheBrowser() throws Exception {
        var calls = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            boolean list = exchange.getRequestURI().getPath().endsWith("list.json");
            byte[] reply = (list ? "[]" : "{\"status\": \"0\", \"program_output\": \"Hi\"}").getBytes();
            exchange.sendResponseHeaders(list || calls.incrementAndGet() == 1 ? 200 : 429, reply.length);
            exchange.getResponseBody().write(reply);
            exchange.close();
        });
        server.start();
        try {
            var runner = new RunController(json, "http://localhost:" + server.getAddress().getPort());
            var hello = new RunController.RunRequest("java", "public class Main {}", "");
            assertEquals("Hi", runner.run(hello).output());
            assertEquals("Hi", runner.run(hello).output());
            assertEquals(1, calls.get());

            var busy = runner.run(new RunController.RunRequest("java", "public class Other {}", ""));
            assertEquals("class Other {}", busy.ask().body().get("code"));
            assertTrue(busy.ask().url().endsWith("/compile.json"));
        } finally {
            server.stop(0);
        }
    }
}
