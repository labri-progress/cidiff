# AGENTS.md

CiDiff is a Java command line tool that diffs two CI build logs, typically a passing one (left) and a failing one (right). It is the implementation behind the ISSTA 2025 paper cited in `README.md`.

## Build and test

A JDK 25 is required for compilation (Gradle toolchain, not downloaded automatically). Point `JAVA_HOME` to it if your default JDK is not supported by the Gradle version of the wrapper.

```bash
./gradlew build                            # compile, test, install the CLI
./gradlew test                             # tests only
./gradlew test --tests "*SeedDifferTest"   # a single test class
```

CI runs `./gradlew build` and then the installed CLI on one pair of logs, on pushes and pull requests to `main`. It is skipped when only Markdown files or `docs/` change. No linter or formatter is configured.

## Run

`build` installs the CLI in `build/install/cidiff-shadow/bin/`.

```bash
build/install/cidiff-shadow/bin/cidiff \
  data/samples/cidiff_75/pass.log data/samples/cidiff_75/fail.log \
  --client metrics
```

- Run it with `--help` to list the options and their defaults.
- `JSON_V1` is the format for automation, described in `docs/json-report.md`. It reports line numbers of the original files. The older `JSON` client reports parsed indexes.
- `LLM` is a short report for language models, limited by `--limit`. It uses the `AlignedLog` of the TUI.
- The `METRICS` client is the quickest way to see the effect of an algorithm change.
- `TUI` needs an interactive terminal. To check it from a script, run it in `tmux` and read the screen with `tmux capture-pane -p`.
- `HTML` writes to `diff.html` by default (option `--output`). That file is not ignored by git, but `output*.html` is.

## Release

Release only when a maintainer asks for it, and agree on the version first. The versions 0.x make no compatibility promise. Then:

1. Check that `main` is up to date and that CI passed on its last commit.
2. Preview the notes with `.github/release-notes.sh v0.0.2`. They list the `feat`, `fix` and breaking commits since the previous version.
3. Put the new version in the example of the action in `README.md`, and push it to `main`.
4. Push the tag: `git tag v0.0.2 && git push origin v0.0.2`. The workflow `release.yml` builds and tests the commit, then publishes `cidiff.jar` and `cidiff.zip` in a GitHub release.
5. Download both files from `https://github.com/labri-progress/cidiff/releases/latest/download/`, and check `--version` and a comparison.
6. If the notes need an introduction, change them with `gh release edit`.

The version comes from the tag, and is `dev` in the other builds. The names of the files must not change, because the README links to them. After a change of the workflow or of the packaging, try it first with a tag such as `v0.0.2-rc1`, which makes a pre-release, then delete it with `gh release delete v0.0.2-rc1 --cleanup-tag`. Never move or reuse the tag of a published version.

## Architecture

All code is in `org.github.cidiff`. `CiDiff.main` runs a pipeline of three stages, each selected by an option:

1. `LogParser` (`parsers/`) turns a file into a `List<Line>`.
2. `LogDiffer` (`differs/`) turns two lists of lines into a `Pair<List<Action>>`, one list per side. `SEED` is the default algorithm.
3. `DiffClient` (`clients/`) displays the result. The `HTML` client uses the Mustache template `report.mustache` in `src/main/resources`.

Other important files:

- `clients/tui/`: the terminal client, built on TamboUI. `AlignedLog` (rows, changes) and `Folds` do not depend on the library, `DiffScreen` handles the keys and the drawing. `TuiTest` renders the screen to text, without a terminal.
- `CiDiff` and `GitHubCommand`: the commands `cidiff` and `cidiff gh`, declared with picocli. Both share `Options`.
- `HtmlClient` and `report.mustache`: the web page. The lines and the folds are plain HTML from `AlignedLog` and `Folds`. The page must load nothing and stay readable without scripts, so its script only adds the shortcuts, the buttons, the search and the overview. The browser skips the blocks of rows that are off screen and only estimates their height, so check the jumps on a large log after a change, in Firefox, Chrome and Safari. Keep the shared keys aligned with `DiffScreen`, and update `docs/shortcuts.md`.
- `action.yml` and `ActionCommand`: the GitHub action, which runs the hidden command `cidiff action`. The logic is in Java, with tests. The action downloads the jar of its version, or builds it from source for a branch or a commit. `actionlint` does not check `action.yml`, so try a change on a branch with a job that fails. It must never make the job of a project fail. Its summary uses the ranking of `LlmClient`.
- `Options`: every shared option, with its default value and typed accessor.
- `AutoLogParser`: the default parser. It tries the timestamp formats of the CI services on every line, so add a new format there. It must read the annotated failing logs like the `GITHUB` parser, apart from the terminal codes, because the annotations are indexes of lines. A test checks it.
- `Metric`: line similarity functions used by the differs. `LOGSIM` is the default.
- `LCS`: generic Myers and Hirschberg implementations, adapted from Apache Commons (see `NOTICE`).
- `Utils.alignLines`: pads both sides so that matching lines face each other.
- `GitHubLogs`: finds and downloads the two logs of `cidiff gh` with the `gh` command line tool. `GitHubLogsTest` replaces `gh` with fixed answers, so also try the command on a real repository after a change. Its messages go to the error stream, because the standard output is for the report.

Dependabot opens grouped update pull requests every month (`.github/dependabot.yml`). CI does not check licenses, or the TUI in a real terminal, so check them by hand before merging.

When you add or update a dependency, check its license. The build copies the license files found in its jar. If there is none and the license is not Apache 2.0, add its text to `licenses/`. Credit adapted code in the header of the file and in `NOTICE`.

To add a parser, differ, client or metric, implement it and register it in the matching enum (`LogParser.Type`, `LogDiffer.Algorithm`, `DiffClient.Type`, `Metric`). The help text lists the values of these enums automatically.

To add an option, declare a field with `@Option` in `Options`, with its default as initial value, and add an accessor. Its `order` chooses its group in the help. If only one parser or client uses it, reject it with the others in `rejectIgnored`. Cover it in `OptionsTest`.

## Pitfalls

- `Line.raw()` is the text from the file and `Line.value()` is the cleaned text. Compare lines on `value()`.
- `Line.index()` is the position in the parsed list. Differs use it to index their action arrays. It is not the line number in the file when blank lines are skipped, which is the default. Use `Line.lineNumber()` (starting at 1) to refer to the original file, and pass it to the `Line` constructor when writing a parser.
- Each side must have exactly one action per line, in line order. `ADDED` actions have a null `left` and `DELETED` actions have a null `right`.
- `HASH` does not mark moved lines: its unchanged and updated lines can be out of order. `Utils.alignLines` expects them in order, so the side by side clients can face lines that do not match.
- `Utils.alignLines` changes the index of the lines it receives, and `AlignedLog` calls it. Compare the logs again for each client.
- The `DRAINSIM` metric relies on the static `Drain.INSTANCE`, which only the `DRAIN` parser sets. Without it, every similarity is 0.
- The `GITHUB` parser only strips timestamps at the very start of a line. Logs with job and step columns before the timestamp (such as `data/samples/cidiff_11`, from `gh run view --log`) need the `AUTO` parser, otherwise almost nothing matches.
- Parse the two logs to compare with `LogParser.parse(left, right, options)`. The `DRAIN` parser needs both to find the same templates in each log.

## Tests

Tests use JUnit 5. For differs, build inputs with `TestHelpers.makeLog` and check results with `TestHelpers.assertActions`. Expected actions are written `ADDED`, `DELETED` or `TYPE:index`, where `index` is the 0-based index of the matching line on the other side.

## Data

- `data/annotated/`: 100 pairs of logs (`success.log`, `failure.log`) with annotated error lines, from the paper. After a change of an algorithm, run `./gradlew -q evaluate` to see its precision and recall, and add options such as `--args="--differ lcs"` to compare other options. `EvaluationTest` fails when the default options become less accurate than in the paper. The line numbers follow a special rule, described in its `README.md`.
- `data/samples/`: a few difficult pairs (`pass.log`, `fail.log`) to try CiDiff.

Do not edit, reformat or regenerate these files unless asked. Some logs are large, so search them rather than reading them whole.

## Conventions

- Indent with tabs.
- Use Conventional Commits, for example `feat: ...`, `fix: ...`, `doc: ...`.
