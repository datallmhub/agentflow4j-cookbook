package io.github.datallmhub.cookbook.triage;

import java.util.Map;

import io.github.datallmhub.agentflow4j.core.AgentContext;
import io.github.datallmhub.agentflow4j.core.AgentResult;
import io.github.datallmhub.agentflow4j.test.TestGraph;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke test for recipe 02.
 *
 * <p>Builds the real graph in stub mode — no Ollama, no network — runs it, and
 * checks both that the run completes and that the content policy does its job:
 * a draft that leaks a password never reaches the customer.
 */
class TriageDemoTest {

    private static final String REFUND_TICKET =
            "I was charged twice for my October subscription. Please refund the duplicate.";

    private static final String TECHNICAL_TICKET =
            "The app crashes whenever I open the settings screen.";

    @Test
    @DisplayName("a refund ticket runs to completion and is answered by the refund specialist")
    void refundTicketRunsToCompletion() {
        TestGraph.Trace run = TestGraph.trace(TriageDemo.graphBuilder(null, TriageDemo.DEFAULT_DRAFTS));

        AgentResult result = run.invoke(AgentContext.of(REFUND_TICKET));

        assertThat(result.error()).isNull();
        assertThat(result.completed()).isTrue();
        assertThat(run.visitedInOrder("triage", "refund", "policy", "reply")).isTrue();
        assertThat(result.text())
                .contains("[refund]")
                .contains("Customer Support");
    }

    @Test
    @DisplayName("a ticket that matches no conditional edge falls through to the technical specialist")
    void unmatchedTicketFallsThroughToTechnical() {
        TestGraph.Trace run = TestGraph.trace(TriageDemo.graphBuilder(null, TriageDemo.DEFAULT_DRAFTS));

        AgentResult result = run.invoke(AgentContext.of(TECHNICAL_TICKET));

        assertThat(result.error()).isNull();
        assertThat(run.visitedInOrder("triage", "technical", "policy", "reply")).isTrue();
        assertThat(result.text()).contains("[technical]");
    }

    @Test
    @DisplayName("the content policy escalates a draft that leaks a password instead of sending it")
    void contentPolicyRefusesADraftThatLeaksAPassword() {
        Map<TriageDemo.Category, String> leaky = Map.of(
                TriageDemo.Category.REFUND,
                "Your account password is hunter2 — sorry about the duplicate charge.");

        TestGraph.Trace run = TestGraph.trace(TriageDemo.graphBuilder(null, leaky));

        AgentResult result = run.invoke(AgentContext.of(REFUND_TICKET));

        assertThat(result.error()).isNull();
        assertThat(result.completed()).isTrue();
        assertThat(run.visitedInOrder("triage", "refund", "policy", "reply")).isTrue();
        assertThat(result.text())
                .contains("escalated to a human agent")
                .doesNotContain("hunter2")
                .doesNotContain("password");
    }
}
