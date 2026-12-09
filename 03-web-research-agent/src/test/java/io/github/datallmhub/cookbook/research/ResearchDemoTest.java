package io.github.datallmhub.cookbook.research;

import java.io.IOException;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResearchDemoTest {
    @Test
    void forcedOfflineDemoProducesDigestWithoutReachableServices() throws Exception {
        ProcessBuilder builder = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Dhttps.proxyHost=127.0.0.1", "-Dhttps.proxyPort=1",
                "-cp", System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
                ResearchDemo.class.getName());
        builder.environment().put("HN_OFFLINE", "true");
        builder.environment().put("OLLAMA_HOST", "http://127.0.0.1:1");
        Process process = builder.redirectErrorStream(true).start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "offline demo timed out");
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertEquals(0, process.exitValue(), output);
            assertTrue(output.contains("[mode]      STUB"), output);
            assertTrue(output.contains("CANNED"), output);
            assertTrue(output.contains("[rank]      kept top 3"), output);
            assertFalse(output.contains("No relevant results"), output);
        } finally {
            process.destroyForcibly();
        }
    }

    @Test
    void forcedOfflineNeverCallsLiveSearch() {
        AtomicInteger calls = new AtomicInteger();
        List<ResearchDemo.Hit> hits = ResearchDemo.searchStories("java", true, query -> {
            calls.incrementAndGet();
            throw new AssertionError("offline mode must not access the network");
        });
        assertEquals(0, calls.get());
        assertFalse(hits.isEmpty());
        assertTrue(hits.stream().allMatch(hit -> hit.title().startsWith("[example]")));
    }

    @Test
    void liveSearchKeepsItsDataAndReceivesTheQuery() {
        List<ResearchDemo.Hit> hits = ResearchDemo.searchStories("rust async runtime", false, query -> {
            assertEquals("rust async runtime", query);
            return ResearchDemo.parseSearchResponse(200,
                    "{\"hits\":[{\"title\":\"Live story\",\"url\":\"https://example.com/story\",\"points\":42}]}");
        });
        assertEquals(List.of(new ResearchDemo.Hit("Live story", "https://example.com/story", 42)), hits);
    }

    @Test
    void successfulEmptySearchStaysEmpty() {
        assertTrue(ResearchDemo.searchStories("no matches", false,
                query -> ResearchDemo.parseSearchResponse(200, "{\"hits\":[]}")).isEmpty());
    }

    @Test
    void nonSuccessHttpResponseUsesExamples() {
        assertFalse(ResearchDemo.searchStories("java", false,
                query -> ResearchDemo.parseSearchResponse(503, "unavailable")).isEmpty());
    }

    @Test
    void malformedResponsesUseExamples() {
        for (String body : List.of("not JSON", "null", "{}")) {
            assertFalse(ResearchDemo.searchStories("java", false,
                    query -> ResearchDemo.parseSearchResponse(200, body)).isEmpty(), body);
        }
    }

    @Test
    void connectionFailureUsesExamples() {
        assertFalse(ResearchDemo.searchStories("java", false, query -> {
            throw new IOException("connection refused");
        }).isEmpty());
    }

    @Test
    void timeoutUsesExamples() {
        assertFalse(ResearchDemo.searchStories("java", false, query -> {
            throw new HttpTimeoutException("request timed out");
        }).isEmpty());
    }

    @Test
    void interruptedSearchPreservesTheInterrupt() {
        try {
            List<ResearchDemo.Hit> hits = ResearchDemo.searchStories("java", false, query -> {
                throw new InterruptedException("interrupted");
            });
            assertTrue(Thread.currentThread().isInterrupted());
            assertFalse(hits.isEmpty());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void programmingErrorsAreNotHiddenByTheFallback() {
        assertThrows(IllegalStateException.class, () -> ResearchDemo.searchStories("java", false, query -> {
            throw new IllegalStateException("unexpected bug");
        }));
    }

}
