# Contributing to the AF4J Cookbook

Thanks for adding a recipe. Keep this guide short: a new recipe is a small Maven module that runs in stub mode, with no API key and no Ollama.

## Build and run

From the cookbook root:

```bash
mvn -DskipTests install
mvn -pl <module> exec:java
```

Replace `<module>` with the recipe directory, for example `01-rag-agent`.

CI sets `OLLAMA_HOST=http://127.0.0.1:1`, then builds every module with `mvn -B -DskipTests install`. That reactor build compiles `03-web-research-agent` too. Before the smoke runs, CI runs `unset OPENHANDS_API_KEY`: recipe 11 uses its local stub only when that variable is absent, and an empty value is not the same as unset. CI then runs each self-contained module with `mvn -B -pl "$module" exec:java`, and skips running `03-web-research-agent`, which still calls the public Hacker News API.

## Recipe layout

Each recipe is a `NN-name/` module with:

- `pom.xml`
- `README.md`
- one runnable `main` under `src/main/java/`

## Stub mode

Stub mode means the recipe does not call a model service: no API key and no Ollama. It does not mean Maven needs no network. The build can still download dependencies.

Do not require a live model for the default run.

## Recipe README sections

A recipe README uses these sections:

- What you'll build
- Run it
- Key concepts demonstrated
- Why this matters in production
- Next steps
- Files

## Where to list a new recipe

Add the new recipe in all three places:

- the `<module>` list in the parent `pom.xml`
- the recipe table in the root [README](README.md)
- [`llms.txt`](llms.txt)

## Propose a recipe first

Open an issue that describes the scenario before writing the recipe. The cookbook adds recipes that solve a concrete production problem, not a toy demo.
