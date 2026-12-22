# JSON report

```bash
cidiff pass.log fail.log -o parser GITHUB -o client JSON_V1
```

The command writes one JSON object to stdout:

```json
{"schema_version":1,"changes":[{"type":"DELETED","old_line":3,"new_line":null},{"type":"ADDED","old_line":null,"new_line":7}]}
```

Line numbers are 1-based positions in the original files. LF and CRLF advance the line number. A standalone carriage return can separate progress messages for matching, but the messages still belong to the same source line. Skipping blank lines does not shift these positions.

The report emits one record per distinct combination of type, old line, and new line, with `null` for a missing side. Change types are `ADDED`, `DELETED`, `UPDATED`, `MOVED_UNCHANGED`, and `MOVED_UPDATED`. Records sort by old line (or new line for additions), then by old line, new line, and type. Missing lines sort last when breaking ties.

A successful comparison exits with status 0 even when there are changes. The older `JSON` client is still available. It reports positions in the parsed logs instead of line numbers.
