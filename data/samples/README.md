# Sample logs

These pairs of logs are difficult or typical cases, used to try CiDiff. They are not a dataset: use `../annotated` to evaluate an algorithm.

| Directory | Interest |
|---|---|
| `cidiff_75` | Small log of GitHub Actions, also used by the CI of CiDiff. |
| `cidiff_11` | Job and step columns before the timestamps, which the `GITHUB` parser does not handle. |
| `assertj_1944` | Many updated and moved lines, with progress bars. |
| `astor_1278` | A line of more than 200,000 characters, and logs of very different sizes. |
| `juliac_789` | The longest logs, with about 19,000 lines. Useful to measure the speed. |

To measure the speed on the longest logs:

```bash
time build/install/cidiff-shadow/bin/cidiff \
  data/samples/juliac_789/pass.log data/samples/juliac_789/fail.log -o client METRICS
```

## Layout

Each directory contains:

- `pass.log`: a passing build log.
- `fail.log`: a failing build log.
- `groundtruth`: the lines of `fail.log` with the relevant error messages.

The first line of `groundtruth` is the format of the logs: `DEFAULT`, `RAW_GITHUB` (timestamps) or `FULL_GITHUB` (job and step columns, then timestamps). Each other line is an interval (`E 34-45`) or a single line (`E 56`). `E` marks an error message. `C` marks lines that give some context to the error before it.

Line numbers start at 1. A carriage return alone, as in progress bars, also ends a line. These numbers can therefore be higher than those of a text editor, or those reported by CiDiff.

## Origin

The logs come from the public continuous integration of open source projects. The name of each directory starts with the name of the project. They are included for research purposes and belong to their respective projects: the license of CiDiff does not apply to them.
