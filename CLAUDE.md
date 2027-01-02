# Reversi Spring

## Overview

This is a Spring Boot Reversi web app. It uses Java 25, Spring Boot 4.2, Maven, and JUnit 5. The browser sends commands to `POST /FrontController` and receives JSON callbacks to run in the browser.

## Requirements

- Host requirements are Docker, `jq`, and Python 3; `scripts/mvn.sh` runs Maven in `maven:3-eclipse-temurin-25`.
- Maven dependencies use `~/.cache/reversispring` or the `XDG_CACHE_HOME` cache root. The first run may take time while dependencies download.

## Commands

```sh
scripts/test.sh [Class | Class#method]
scripts/mvn.sh <args>
scripts/smoke-image.sh <image>
scripts/shared-hooks.sh sync <sha>
scripts/shared-hooks.sh check
scripts/shared-page.sh sync <tag>
scripts/shared-page.sh check # needs network
scripts/hooks-test.sh # after changing .claude/ or .agents/
scripts/check.sh     # Java and hook tests in parallel
```

- `scripts/browser-test.sh <image>` runs the reversigo live browser game test against a built image. CI runs it after the image smoke test.

## Architecture

- `src/main/java/jp/gr/java_conf/yuta_yoshinaga/reversi/` contains `ReversispringApplication`, and four packages: `model/` (rules, play, CPU, settings, events), `usecase/` (game operations), `adapter/` (JSON replies), and `controller/` (requests, session, cookie).
- `ReversiController` handles `POST /FrontController`; `func` selects `setSetting`, `resume`, `reset`, `reversiPlay`, `undo`, or `redraw`. It answers 400 for invalid settings and 409 when there is no game. The contract is `docs/page-server-contract.md` in reversigo.
- `CrossSiteFilter` answers commands from other sites with 403. `NoCacheFilter` makes browsers check every file. `SecureHeadersFilter` sets content type and referrer protection headers before other filters run.
- `src/main/resources/static/` is a copy of the page of reversigo at the tag in `scripts/shared-page.version`, and CI compares them. Do not edit it here: change reversigo, then run `scripts/shared-page.sh sync <tag>`. `shared-page-update.yml` opens a PR for a new release every Monday.
- `ReversiPlay` collects immutable `ReversiEvent` values. `ReversiInteractor` runs game operations, and `ReversiJsonPresenter` turns the events into the callbacks that the browser runs.
- The HTTP session attribute `rvPlay` holds the `ReversiPlay` board. After a restart, `GameCookie` replays the moves from the `reversi-game` cookie. Ended games are not kept in the cookie. When changing its format, increment the version and keep reading the previous one.
- CPU moves use `java.util.Random`. `ReversiController` gives one source to every game; a test passes its own to the constructor, or to `ReversiPlay.setR` when it has no controller. Tests can set a board directly with `Reversi.setMasuStsForcibly`.

## Testing

- Tests are in `src/test/java/jp/gr/java_conf/yuta_yoshinaga/reversi/test/`, package `jp.gr.java_conf.yuta_yoshinaga.reversi.test`. `ReversispringApplicationTests` only checks context startup.
- `ReversiControllerTest` checks the replies that the shared page relies on. `GoldenTest` compares the replies with the recorded games of reversigo in `testdata/golden/`; never change those records to match this server. New test classes must end in `Test.java`. Surefire fails the build when it finds no tests. Existing `flag = false; if (cond) flag = true; assertTrue(flag);` tests do fail when the condition is false, but new tests should use `assertEquals` to show expected and actual values. Aim for at least 80% line coverage for each changed model, use case, or adapter class; do not lower the target.

## File care

- Line endings are mixed: `controller/ReversiController.java`, `model/{ReversiConst,ReversiPlay,ReversiSetting}.java`, most tests in `reversi/test/`, and `README.md` use CRLF; other Java files (including `ReversispringApplicationTests.java`) and `pom.xml` use LF. Preserve endings and tab indentation.
- `.github/workflows/api-docs.yml` generates the API documentation from `Doxygen/Doxyfile.doxy` and publishes it to https://yuta-yoshinaga.github.io/reversispring/ on every push to `develop`. Missing class, member, parameter, or return descriptions make it fail. Do not commit `Doxygen/html/`. Keep only README images in `docs/`.
- `.claude/hooks/shared-hooks.manifest` lists repo-standards copies. CI checks diffs. Fix them there, then run `scripts/shared-hooks.sh sync <sha>` with that main commit. Java checks belong in `.claude/hooks/java-commit-gate.sh`.
- In this repository, every file of `model/`, `usecase/`, and `adapter/` is a copy of reversijava; `scripts/check_design.py` of repo-standards has the list, and CI fails when one differs from `develop` there. Change them in the source, then run `check_design.py sync reversispring`.

## Git workflow

- `develop` is the default branch and PR target. Required PR checks are `Hook Tests`, `Java Tests`, `Deploy Image`, and `Shared Page` from `.github/workflows/ci.yml`, the three CodeQL checks, and, on `develop`, `Build API Docs`.
- Renovate opens PRs against `develop` every Monday from 00:00 to 09:00 Asia/Tokyo, waits 7 days after release, and does not automerge. Only JDK versions with long-term support (25, 29, 33, and so on) are offered, in one pull request for every build file; update the JDK number in the documents by hand. It also tracks Doxygen; its pull request changes the release and `DOXYGEN_SHA256` together. `release-tag.yml` updates are grouped separately because PR checks cannot verify them.
- When Java or `pom.xml` is staged, the commit hook runs tests. Stage with `git add`, then run `git commit` by itself.
- `dele-receipt` checks Go and frontend only; use `scripts/check.sh` for Java and hook checks.
- Render runs the root Dockerfile in one service: `master` deploys to `reversispring`. There is no development service because the free plan allows 25 services, so check `develop` with the image below before a release. Build Filters are `Dockerfile`, `.dockerignore`, `pom.xml`, and `src/**`; a push that changes only other files does not deploy. Add files here and to the filter list when the image starts using them.
- The Verify Deploy workflow checks production after pushes to `master` and daily. `GET /version` returns the running `RENDER_GIT_COMMIT`; `scripts/verify-deploy.sh` accepts the expected commit or an older commit with the same Render Build Filter files.
- When changing `Dockerfile`, run `docker build -t reversispring .` and `scripts/smoke-image.sh reversispring`.
- Every push to `master` creates a tag and GitHub release (`release-tag.yml`). Pushes, PR creation, and merges require the user's explicit instruction in the current session.

## Commit message format

Use Conventional Commits: `<type>[optional scope]: <description>`. Use a short, lowercase, imperative description without a period.

## Core principles

- Keep changes focused and find the cause of a bug.
- Add or update unit tests with implementation changes.
- Keep tests deterministic and compare expected values directly.
- Write Java compatible with Java 25.

## Skill routing

- Coverage work: `coverage-gate` skill.
- Preparing or landing a pull request: `land-pr` skill.
- Proving a test catches a regression: `mutation-proof` skill.
- Reviewing tests for assertions that do not check behavior: `vacuous-test-hunter` agent.
- Java-specific rules: `.claude/rules/java.md`.
