# Shortcuts

The terminal interface (`--client tui`) and the web page (`--client html`) share their main shortcuts. Lowercase goes to the next one and uppercase to the previous one.

| Key | Terminal | Web page |
|---|---|---|
| `c` / `C` | next / previous change | same |
| `a` / `A` | next / previous group of added lines | same |
| `d` / `D` | next / previous group of deleted lines | same |
| `m` | other side of a moved line | same |
| `f` | open or close all folds | same |
| `/` | search in both logs, ignoring case | same |
| `s` / `S` | next / previous search result | same |
| `Esc` | clear the search | leave the search box, then clear the search |
| `Home` / `End` | start / end of the log | same |
| `Enter` | open or close the fold at the current line | next result, in the search box |
| `h` `j` `k` `l`, arrows | move around | the arrows scroll |
| `Page Up`, `Page Down`, `Space` | move by a page | scroll by a page |
| `g` / `G` | start / end of the log | |
| `Tab` | switch between the logs in a narrow terminal | |
| `q` | quit | |

The buttons at the top of the web page do the same and show the keys. They can also go to the next updated or moved lines. A click on a fold opens or closes it, and a click on the number of a moved line goes to its other side.

## Changes

A change is a group of consecutive changed lines. A new one starts wherever a kind of change begins, for example at the first added line after an updated one. Deleted lines facing added lines are a single change.

"Next" and "previous" start from the current line, which is the same for both logs. Scrolling with the mouse does not move it, but a click does. After the last change, "next" goes back to the first one, and "previous" goes from the first one to the last one. So at the start, "previous" goes to the end of the log, where the error often is. In the web page, no line is selected at first.

## Display

In the terminal, added lines are marked with `+`, deleted lines with `-`, updated lines with `~` and moved lines with `>`. When the terminal has fewer than 100 columns, it shows one log at a time.

In the web page, added lines are green, deleted lines red, updated words yellow and moved lines purple. The strip on the right shows where the changes are in the whole log, and a click goes there. The lines, the colors and the folds work without scripts, but not the shortcuts, the buttons and the strip.
