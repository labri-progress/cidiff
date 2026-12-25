# Shortcuts

The terminal interface (`-o client TUI`) and the web pages (`-o client HTML` and `-o client FILTERED_HTML`) share most of their shortcuts. Lowercase goes to the next one and uppercase to the previous one.

| Key | Terminal | Web pages |
|---|---|---|
| `c` / `C` | next / previous change | same |
| `a` / `A` | next / previous group of added lines | same |
| `d` / `D` | next / previous group of deleted lines | same, only in `HTML` |
| `m` | other side of a moved line | same, only in `HTML` |
| `Enter` | open or close the fold at the current line | same |
| `f` | open or close all folds | same |
| `/` | search in both logs, ignoring case | search in the current log |
| `s` / `S` | next / previous search result | same, and opens the search box |
| `Esc` | clear the search | close the search box |
| `Tab` | switch between the logs in a narrow terminal | go to the other log, only in `HTML` |
| `h` `j` `k` `l`, arrows | move around | same |
| `Page Up`, `Page Down`, `Space` | move by a page | same |
| `g` / `G` | start / end of the log | same |
| `Home` / `End` | start / end of the log | start / end of the line |
| `q` | quit | |

## Changes

A change is a group of consecutive changed lines. A new one starts wherever a kind of change begins, for example at the first added line after an updated one. Deleted lines facing added lines are a single change.

"Next" and "previous" start from the current line, which is the same for both logs. Scrolling with the mouse does not move it, but a click does.

## Display

In the terminal, added lines are marked with `+`, deleted lines with `-`, updated lines with `~` and moved lines with `>`. When the terminal has fewer than 100 columns, it shows one log at a time.

In the web pages, added lines are green, deleted lines red, updated words yellow and moved lines purple. In `HTML`, a blue line at the top marks the log that receives the shortcuts, and a click on a moved line brings its other side in front of it.
