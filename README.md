<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/logo-name-dark.svg">
  <img src="docs/logo-name.svg" alt="cidiff" height="80">
</picture>

**Find why your CI build broke without reading the whole log.**

CiDiff compares the failing log with the last one that passed and shows you the lines that matter. In the example below, that is 18 lines out of 570. A plain `diff` drowns in timestamps, durations and lines that moved. CiDiff is built to see past them.

![Side by side report: the passing log on the left, the failing log with the error highlighted on the right](docs/screenshot.png)

CiDiff comes from a [research paper](https://doi.org/10.1145/3728966) published at ISSTA 2025. On 100 failing logs annotated by hand, the lines it reports as added contain on average 91% of the lines that explain the failure.

## Quick start

Install JDK 25, then clone and build the repository.

```bash
git clone https://github.com/labri-progress/cidiff.git
cd cidiff
./gradlew build
```

Compare the two logs of the screenshot, which come with the repository:

```bash
build/install/cidiff-shadow/bin/cidiff \
  data/samples/cidiff_75/pass.log data/samples/cidiff_75/fail.log \
  -o parser GITHUB
```

It prints the 18 added lines, out of 570 in the failing log. The rest of this page assumes that `build/install/cidiff-shadow/bin` is in your `PATH`.

## Usage

```bash
cidiff PASSING_LOG FAILING_LOG -o KEY VALUE -o KEY VALUE
```

**For GitHub Actions logs, always add `-o parser GITHUB`.** It removes the timestamp at the start of each line. With the default parser, the timestamps make almost every line look different. Use the raw log of a job: `gh run view --log` adds the job and step names before the timestamp, which CiDiff does not remove.

### GitHub Actions

With [`gh`](https://cli.github.com), the GitHub command line tool, installed and logged in, CiDiff finds and downloads the two logs itself:

```bash
cidiff gh                 # the latest failure of the current branch, or else of the repository
cidiff gh OWNER/REPO      # the latest failure of another repository
cidiff gh RUN_URL         # a given run, or a given job of a run
```

It compares the failed job with the same job in the last run that passed before it, on the same branch or else on the default branch. When several jobs failed, it takes the first one and lists the others. Choose one with `--job NAME`, placed before the `-o` options.

This command sets the parser to `GITHUB` and opens the terminal interface. When the output is not a terminal, it prints the added lines. Use `-o client` to see the result in another way.

### Clients

Choose how to see the result with `-o client`:

| Client | Result |
|---|---|
| `CONSOLE` | prints the added lines (default) |
| `TUI` | both logs side by side in the terminal |
| `HTML` | both logs side by side in a web page, as in the screenshot, with the unchanged parts folded |
| `FILTERED_HTML` | only the failing log in a web page, with the parts far from a change folded |
| `SWING` | a desktop window |
| `METRICS` | the number of lines of each kind |
| `JSON_V1` | a report for scripts |

The web pages are written to `diff.html`, or to the path given with `-o client.html.output`. They need an internet connection to load the editor that displays the logs.

Run `cidiff` without arguments to list all the options.

### Terminal interface

```bash
cidiff pass.log fail.log -o parser GITHUB -o client TUI
```

![Terminal interface: the passing log on the left, the failing log with the error in green on the right, and the shortcuts at the bottom](docs/screenshot-tui.png)

It shows both logs side by side and folds the long unchanged parts. Added lines are marked with `+`, deleted lines with `-`, updated lines with `~` and moved lines with `>`. When the terminal has fewer than 100 columns, it shows one log at a time.

| Key | Action |
|---|---|
| `c` / `C` | next / previous change: a line or group of lines of the same kind |
| `a` / `A` | next / previous group of added lines |
| `d` / `D` | next / previous group of deleted lines |
| `m` | other side of a moved line |
| `Enter` | open or close the fold at the current line |
| `f` | open or close all folds |
| `/` | search, ignoring case |
| `s` / `S` | next / previous search result |
| `Esc` | clear the search |
| arrows, `Page Up`, `Page Down`, `Home`, `End` | move around (also `h` `j` `k` `l`, `Space`, `g`, `G`) |
| `Tab` | switch between the logs in a narrow terminal |
| `q` | quit |

### Web page shortcuts

The `HTML` and `FILTERED_HTML` pages have the same shortcuts as the terminal interface, except:

- `s` and `S` also open the search box, and the search only looks at the current log.
- `Home` and `End` go to the start and the end of the line. Use `g` and `G` for the log.
- `Tab` goes to the other log in `HTML`, where a blue line marks the log in use. `Tab`, `d` and `m` do nothing special in `FILTERED_HTML`, which only shows the failing log.
- There is no `q`. Close the page instead.

### JSON report

```bash
cidiff pass.log fail.log -o parser GITHUB -o client JSON_V1
```

```json
{"schema_version":1,"changes":[{"type":"DELETED","old_line":3,"new_line":null},{"type":"ADDED","old_line":null,"new_line":7}]}
```

The line numbers are those of the original files. The format is described in [docs/json-report.md](docs/json-report.md).

## Dataset

The 100 annotated pairs of logs are in [`data/annotated`](data/annotated). The complete dataset of the paper, with 17,906 pairs, is on [Zenodo](https://doi.org/10.5281/zenodo.15527909).

## Citation

If you use CiDiff in an academic work, we would love if you cite the following article:

```bibtex
@article{10.1145/3728966,
  author = {Hubner, Nicolas and Falleri, Jean-R{\'e}my and Uricaru, Raluca and Degueule, Thomas and Durieux, Thomas},
  title = {What Happened in This Pipeline? Diffing Build Logs with CiDiff},
  year = {2025},
  issue_date = {July 2025},
  publisher = {Association for Computing Machinery},
  address = {New York, NY, USA},
  volume = {2},
  number = {ISSTA},
  url = {https://doi.org/10.1145/3728966},
  doi = {10.1145/3728966},
  journal = {Proc. ACM Softw. Eng.},
  month = jun,
  articleno = {ISSTA089},
  numpages = {22},
  keywords = {Continuous integration, Build logs, Log differencing}
}
```

## License

CiDiff is available under the [Apache License 2.0](LICENSE). See [NOTICE](NOTICE) for the code and libraries it includes.
