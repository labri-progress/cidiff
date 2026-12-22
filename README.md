<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/logo-name-dark.svg">
  <img src="docs/logo-name.svg" alt="cidiff" height="80">
</picture>

Awesome differ for CI build logs

## Installation

### From source

Install JDK 25, then clone and compile the repository.

```bash
git clone https://github.com/labri-progress/cidiff.git
cd cidiff
./gradlew build
```

The installed launcher is `build/install/cidiff-shadow/bin/cidiff`.

## Usage

The command line is defined as such:

```bash
cidiff LEFT_LOG_FILE RIGHT_LOG_FILE -o KEY VALUE -o KEY VALUE
```

With `LEFT_LOG_FILE` the path the original log file and `RIGHT_LOG_FILE` the path to the modified log file.

Options can be provided after these two mandatory arguments using the following syntax: `-o KEY VALUE`.

Available options are described when you run the program without any arguments

### Terminal interface

```bash
cidiff pass.log fail.log -o client TUI
```

It shows both logs side by side and folds the long unchanged parts. Added lines are marked with `+`, deleted lines with `-`, updated lines with `~` and moved lines with `>`. When the terminal has fewer than 100 columns, it shows one log at a time.

| Key | Action |
|---|---|
| `n` / `p` | next / previous change |
| `a` / `A` | next / previous group of added lines |
| `m` | other side of a moved line |
| `Enter` | open or close the fold at the current line |
| `f` | open or close all folds |
| `/` | search, ignoring case |
| `N` / `P` | next / previous search result |
| `Esc` | clear the search |
| arrows, `Page Up`, `Page Down`, `Home`, `End` | move around (also `h` `j` `k` `l`, `Space`, `g`, `G`) |
| `Tab` | switch between the logs in a narrow terminal |
| `q` | quit |

### JSON report for automation

```bash
cidiff base.log pr.log -o client JSON_V1
```

The command writes one JSON object to stdout:

```json
{"schema_version":1,"changes":[{"type":"DELETED","old_line":3,"new_line":null},{"type":"ADDED","old_line":null,"new_line":7}]}
```

Line numbers are 1-based positions in the original files. LF and CRLF advance the line number. A standalone carriage return can separate progress messages for matching, but the messages still belong to the same source line. Skipping blank lines does not shift these positions.

The report emits one record per distinct combination of type, old line, and new line, with `null` for a missing side. Change types are `ADDED`, `DELETED`, `UPDATED`, `MOVED_UNCHANGED`, and `MOVED_UPDATED`. Records sort by old line (or new line for additions), then by old line, new line, and type. Missing lines sort last when breaking ties.

A successful comparison exits with status 0 even when there are changes. Select `JSON` to use the existing report format.

# Citation

If you CiDiff in an academic work, we would love if you cite the following article:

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

