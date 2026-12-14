# Agent instructions

Canonical rules live in `.cursor/rules/`. Read and follow them before editing.

## Always-on rules

1. `.cursor/rules/change-buckets.mdc` — every change is a refactor or a feature
2. `.cursor/rules/cucumber-e2e.mdc` — the only tests are Cucumber end-to-end scenarios

## Build

- `./gradlew` from the repo root (`gradlew.bat` on Windows)
- Gradle 9.5.1, Kotlin DSL
- There is no unit or programmatic test suite. Cucumber scenarios are the only tests.

The application will follow the day-trader stack as it grows. Do not copy day-trader's unit tests or programmatic end-to-end tests.
