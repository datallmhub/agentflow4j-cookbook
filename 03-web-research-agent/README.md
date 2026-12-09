# Recipe 03 — Web research agent in Java

> **Multi-agent Java workflow that searches the public web (Hacker News) and synthesises a digest** using AF4J + Spring AI. Real HTTP, real ranking, optional LLM summarisation.

---

## What you'll build

```
┌────────┐     ┌──────┐     ┌─────────────┐
│ search │ ──▶ │ rank │ ──▶ │ synthesize  │
└────────┘     └──────┘     └─────────────┘
   HN          top-K by         LLM digest
 Algolia       points         (or fallback)
```

A **search** agent hits the [Hacker News Algolia API](https://hn.algolia.com/api), a **rank** agent keeps the top-5 stories by points, and a **synthesize** agent asks the LLM for a one-paragraph digest with source links.

---

## Run it

```bash
mvn -pl 03-web-research-agent exec:java

# with a custom topic
mvn -pl 03-web-research-agent exec:java -Dexec.args="rust async runtime"
```

Works without an LLM (falls back to a bullet-list digest). Start Ollama with `llama3.2:3b` for a true natural-language digest.

For a repeatable run without the Hacker News service:

```bash
HN_OFFLINE=true mvn -pl 03-web-research-agent exec:java
```

`HN_OFFLINE=true` skips the HN request and uses three fixed, clearly labelled example stories. Their point counts are illustrative and the stories do not depend on the query. With the variable unset or false, the recipe keeps successful live searches; connection errors, timeouts, non-200 responses and malformed responses fall back to the same examples. A valid search with no matches stays empty.

The `[source]` line reports `LIVE (Hacker News)` or `CANNED examples` with the reason. The separate `[mode]` line still reports whether summarisation uses Ollama or the stub; `HN_OFFLINE` does not change model selection.


---

## Key concepts demonstrated

| Concept | Where in the code |
|---|---|
| **Real-world HTTP call from an agent** | `hackerNewsSearch(query)` uses `java.net.http.HttpClient` — no extra framework needed |
| **Pipeline state** | Each node mutates `HITS` (a `StateKey<List<Hit>>`) which the next node reads |
| **Graceful degradation** | HN failures use labelled canned examples; an offline LLM uses the bullet-list digest |
| **Provider-agnostic chat** | The `synthesize` node uses Spring AI's `ChatClient` — swap Ollama for OpenAI / Mistral / Anthropic in one dependency |

---

## Why a graph instead of a single LLM call?

You could ask an LLM "search HN for X and summarise" — but the LLM can't actually call HN. With a graph:

- **The search step does not ask an LLM to invent sources** — live mode uses API data; offline mode clearly labels its fixed example stories and illustrative points
- **The rank step is testable** — pure function, easy to unit-test
- **The LLM only does what LLMs are good at** — natural language summarisation over a small, trusted input

This is the right division of labour between deterministic code and LLM agents.

---

## Extending it

- **Add a web-fetch node** that follows the top URL and pulls the article body for deeper summarisation
- **Add a `BudgetPolicy`** to cap how many synth calls a single query may trigger
- **Stream tokens** via `Flux<AgentEvent>` for a live "ChatGPT-style" output — see the [HnRadarDemo in the main repo](https://github.com/datallmhub/agentflow4j/blob/main/agentflow4j-samples/src/main/java/io/github/datallmhub/agentflow4j/samples/HnRadarDemo.java)

---

## Files

- [`ResearchDemo.java`](src/main/java/io/github/datallmhub/cookbook/research/ResearchDemo.java)
- [`pom.xml`](pom.xml)

## Tests

```bash
mvn -pl 03-web-research-agent test
```

The focused tests cover forced-offline request suppression, successful and empty live responses, HTTP/parse/connection/timeout failures, and an offline command-line run with unreachable services.
