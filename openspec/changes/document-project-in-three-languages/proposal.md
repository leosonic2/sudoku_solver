# Proposal

## Why

The project has an English README but almost no Java documentation. Contributors who prefer Brazilian Portuguese, Spanish, or English need consistent explanations of the application and its Java code.

## What Changes

- Document Java production and test sources in Brazilian Portuguese, Spanish, and English with concise explanations of contracts, relevant behavior, and test intent.
- Keep `README.md` as the English default and add `README.pt-BR.md` and `README.es.md`, with equivalent project, build, limits, and API information and links between languages.
- Preserve application behavior, public contracts, build configuration, and error messages; this is a documentation-only change.

## Capabilities

### New Capabilities

None. This change documents existing behavior rather than introducing a capability.

### Modified Capabilities

None. Existing behavioral requirements remain unchanged.

## Impact

- Java sources under `src/main/java` and `src/test/java`, through documentation comments only.
- Root README files; the separate `specification/specification.md` is outside scope.
- No runtime, API, or dependency changes are intended.
