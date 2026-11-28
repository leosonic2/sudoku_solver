# Design

## Context

See the proposal for motivation and scope. The current README describes the Spring Boot application, Maven workflow, resource limits, and HTTP API. The Java sources span application startup, API, domain, generation, and solver modules, plus JUnit and Selenium tests; their documentation is currently sparse.

## Goals / Non-Goals

**Goals:**

- Make documentation in the three languages findable, equivalent, accurate, and maintainable.
- Explain meaningful Java contracts and test intent without changing executable code.

**Non-Goals:**

- Translating runtime UI text, API error messages, identifiers, or the separate specification document.
- Introducing documentation generators, dependencies, or application features.

## Decisions

### In-source multilingual documentation

Add concise Javadocs in the source files, using consistently labeled English, Brazilian Portuguese, and Spanish sections. Document every production and test class, public contracts and non-obvious internal behavior, and test intent at a suitable class or case level. Describe parameters, return values, exceptions, invariants, and side effects where relevant; avoid restating obvious implementation details. Explain meaningful existing comments in all three languages where they remain useful.

Keeping translations together makes them discoverable beside the relevant code and easier to review for consistency. Separate language-specific documentation trees would duplicate structure and make it harder to associate explanations with code. Javadocs must remain syntactically valid and should not claim behavior not established by the code.

### Three peer READMEs with an English entry point

Keep `README.md` in English and add `README.pt-BR.md` and `README.es.md` at the repository root. Add links among all three. Each version should cover the same substantive information as the current README, including prerequisites, commands, development, limits, API requests and responses, and errors. Translate explanatory text while preserving commands, paths, JSON keys and examples, property names, codes, and numeric values.

Separate files keep the default concise and the languages easy to navigate; a single three-language README would triple the length of the landing page. When behavior is ambiguous, verify it against sources and existing specifications rather than inventing details.

### Verification

Compare all three READMEs section by section and check links, technical literals, and translated explanations. Review source documentation against both implementation and tests. Inspect the Java diff to confirm that only comments changed, and run the existing Maven test command when prerequisites are available; report any unavailable test infrastructure explicitly.

## Risks / Trade-offs

- **Translations may diverge over time** -> Keep identical section structure and language links, and review all versions together when documentation changes.
- **Comments may become repetitive or inaccurate** -> Focus on contracts and non-obvious behavior, verify against the implementation, and avoid mechanically describing every statement.
- **Long multilingual comments may hinder readability** -> Keep each language section concise and group related explanations at the appropriate class, method, or test level.
- **Browser-based tests require a browser and driver** -> Run the existing test lifecycle with its documented prerequisites and report any failure or limitation rather than silently skipping it.
