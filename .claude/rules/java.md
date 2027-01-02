---
globs: ["**/*.java"]
---
# Java Development Rules

- Use Java 25 syntax and APIs.
- Run tests with `scripts/test.sh`; Java and Maven run through Docker.
- Add a failing test first, then make the smallest change that passes.
- Keep tests deterministic. CPU moves use `Random`; a test can pass its own to `ReversiController` or `ReversiPlay.setR`.
- Compare expected values with `assertEquals`.
- Preserve existing line endings. The repository uses both CRLF and LF.
- Aim for at least 80% line coverage for each changed model, use case, or adapter class. Do not lower the target.
- Remove confirmed dead code when you encounter it.
