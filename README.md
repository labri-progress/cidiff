<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/logo-name-dark.svg">
  <img src="docs/logo-name.svg" alt="cidiff" height="80">
</picture>

**Find why your CI build broke without reading the whole log.**

CiDiff compares the failing log with the last one that passed and shows you the lines that matter. In the example below, that is 18 lines out of 570. A plain `diff` drowns in timestamps, durations and lines that moved. CiDiff is built to see past them.

![Side by side report: the passing log on the left, the failing log with the error highlighted on the right](docs/screenshot.png)

CiDiff comes from a [research paper](https://doi.org/10.1145/3728966) published at ISSTA 2025. On 100 failing logs annotated by hand, the lines it reports as added contain on average 91% of the lines that explain the failure.

## Install

CiDiff needs Java 25 or later. Download the [latest release](https://github.com/labri-progress/cidiff/releases/latest) and unzip it:

```bash
curl -LO https://github.com/labri-progress/cidiff/releases/latest/download/cidiff.zip
unzip cidiff.zip
export PATH="$PWD/cidiff/bin:$PATH"
```

The last line makes the `cidiff` command available in the current terminal. Add the directory to the `PATH` in your shell configuration to keep it. The release also has a single file, `cidiff.jar`, to run with `java -jar cidiff.jar`.

The versions 0.x make no compatibility promise: the options and the reports can change from one to the next.

To build CiDiff from its source code, install JDK 25, clone the repository and run `./gradlew build`. The command is then in `build/install/cidiff-shadow/bin`.

## Compare logs

### From GitHub Actions

With [`gh`](https://cli.github.com), the GitHub command line tool, installed and logged in, CiDiff finds and downloads the two logs itself:

```bash
cidiff gh                 # the latest failure of the current branch, or else of the repository
cidiff gh OWNER/REPO      # the latest failure of another repository
cidiff gh RUN_URL         # a given run, or a given job of a run
```

It opens both logs side by side in the terminal. When the output is not a terminal, it prints the added lines instead.

![Terminal interface: the passing log on the left, the failing log with the error in green on the right, and the shortcuts at the bottom](docs/screenshot-tui.png)

CiDiff compares the failed job with the same job in the last run that passed before it, on the same branch or else on the default branch. When several jobs failed, it takes the first one and lists the others. Choose one with `--job NAME` (or `-j`).

The logs are deleted at the end. To keep them, add `--keep DIRECTORY` (or `-k`): they are written there as `pass.log` and `fail.log`, and replace the files with these names.

### From two files

Give the passing log first, then the failing one. This example compares the logs of the screenshots, which are in the repository:

```bash
cidiff data/samples/cidiff_75/pass.log data/samples/cidiff_75/fail.log
```

In a terminal, it opens both logs side by side. When the output goes to a file or another program, it prints the 18 added lines, out of 570 in the failing log.

CiDiff removes the colors, and the timestamps that GitHub Actions, GitLab and the Timestamper plugin of Jenkins add at the start of each line. Otherwise almost every line would look different. For another prefix of a fixed length, give its number of characters with `--trim`.

It also reads the logs saved with `gh run view --log`, and removes the names of the job and of the step. Compare one job at a time, with `gh run view --log --job ID`.

### In your GitHub workflows

The CiDiff action explains the failures on the page of the run. Add this job at the end of a workflow, and list the jobs to watch in `needs`:

```yaml
  cidiff:
    needs: [build, test]
    if: failure()
    runs-on: ubuntu-latest
    permissions:
      actions: read
    steps:
      - uses: labri-progress/cidiff@v0.1.0
```

When one of them fails, the summary of the run shows the lines that explain it the best, with a link to the full comparison. You need to be logged in to GitHub to open it. The action compares up to 5 failed jobs with the last run of the workflow that passed. If there is none, it says so. A problem in CiDiff does not make the job fail.

| Option | Effect |
|---|---|
| `job` | compare only the job with this name |
| `retention-days` | how many days to keep the comparisons (default: the setting of the repository) |

## Choose the output

Add `--client` (or `-c`) and one of these names to either command, for example `--client html`:

| Client | Result |
|---|---|
| `console` | prints the added lines, or other kinds with `--show added,deleted` (default outside a terminal) |
| `tui` | both logs side by side in the terminal (default in a terminal) |
| `html` | both logs side by side in a web page, as in the first screenshot |
| `metrics` | the number of lines of each kind |
| `llm` | a short report for a language model, with some context around the changes |
| `json_v1` | a [report for scripts](docs/json-report.md) |

`tui` and `html` fold the long unchanged parts. The terminal and the web page share these shortcuts, where uppercase goes to the previous one:

| Key | Action |
|---|---|
| `c` / `C` | next / previous change |
| `a` / `A` | next / previous added lines |
| `d` / `D` | next / previous deleted lines |
| `f` | open or close all folds |
| `/` | search |

The error is often near the end of the log. To start there, press `A` as soon as the logs are open: it goes to the last added lines.

See [all the shortcuts](docs/shortcuts.md).

The `llm` report explains its own format. It has at most 20,000 characters, or the number given with `--limit`. When there is more to say, it keeps the lines that look the most useful, starting with the added lines around an error message. To let a coding agent look at a failure on GitHub Actions, give it this command. It keeps the logs, so the agent can open them at the line numbers of the report:

```bash
cidiff gh --keep /tmp/cidiff --client llm
```

The web page is written to `diff.html`, or to the path given with `--output` (or `-o`). This option alone is enough to get it: `cidiff pass.log fail.log -o report.html`. The page is a single file that needs no internet connection, so you can keep it or send it to someone. It cuts the lines after 5,000 characters.

Run `cidiff --help` or `cidiff gh --help` to list all the options.

## Dataset

The 100 annotated pairs of logs are in [`data/annotated`](data/annotated). The complete dataset of the paper, with 17,906 pairs, is on [Zenodo](https://doi.org/10.5281/zenodo.15527909). The code used in the paper is under the tag [`issta`](https://github.com/labri-progress/cidiff/tree/issta).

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
