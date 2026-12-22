# Annotated pairs

These 100 pairs of GitHub Actions logs were used in the accuracy study of [What Happened in This Pipeline? Diffing Build Logs with CiDiff](https://doi.org/10.1145/3728966) (section 4). They were drawn at random from the complete dataset, among the logs of less than 1,000 lines. One author annotated the failing logs without looking at the passing ones.

## Layout

- `<owner>/<repository>/<run>/success.log`: the log of the passing job.
- `<owner>/<repository>/<run>/failure.log`: the log of the failing job, in the next run.
- `annotations.csv`: the lines of `failure.log` that may explain the failure, one per row. `path` is the directory of the pair and `type` is always `human`.

## Line numbers

The `line` column is not the line number in the file. It starts at 0 and skips the lines that are blank once their timestamp is removed. It is the index reported by the `JSON` client of CiDiff with the `GITHUB` parser and the default options:

```bash
cidiff success.log failure.log -o parser GITHUB -o client JSON
```

The `right` value of the `ADDED` actions can be compared directly to `line`. On these pairs, the added lines have a mean precision of 0.47 and a mean recall of 0.91, as in the paper.

## Evaluation

This command measures the precision and the recall of the default options, then of the given ones:

```bash
./gradlew -q evaluate --args="-o differ LCS"
```

`EvaluationTest` fails when the default options become less accurate than in the paper.

## Origin and license

The files are unmodified copies from the [CiDiff Artifact](https://doi.org/10.5281/zenodo.15527909) by Nicolas Hubner and Jean-Rémy Falleri, licensed under [Creative Commons Attribution 4.0 International](https://creativecommons.org/licenses/by/4.0/). `annotations.csv` is the file `annotator-rust/human.csv` of `cidiff.zip`. The logs were selected from the dataset of Florent Moriconi (Improving software development life cycle using data-driven approaches, PhD thesis, EURECOM, 2024).
