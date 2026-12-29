---
trigger: always_on
---
# Java Rules

- Use Java 8 syntax and APIs (`pom.xml` sets `java.version` to `1.8`).
- Run tests with `scripts/test.sh`; Java is not installed on the host.
- Follow TDD: write a failing test first, then make the minimal change to pass it.
- Keep tests deterministic. Do not rely on randomness (`ReversiPlay.java` uses `Random`); arrange board states directly with `setMasuStsForcibly` from `src/main/java/jp/gr/java_conf/yuta_yoshinaga/reversi/model/Reversi.java`.
- Compare expected values with `assertEquals`.
- Preserve existing line endings (the repository mixes CRLF and LF) and tab indentation.
- Remove confirmed dead code.
