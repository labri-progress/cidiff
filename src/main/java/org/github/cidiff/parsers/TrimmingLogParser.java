package org.github.cidiff.parsers;


import org.github.cidiff.Line;
import org.github.cidiff.LogParser;
import org.github.cidiff.Options;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Trim each line according to the set option (default is no trim).
 */
public final class TrimmingLogParser implements LogParser {

	public List<Line> parse(String file, Options options) {
		final List<Line> log = new ArrayList<>();
		try (LogLineReader reader = new LogLineReader(file)) {
			for (String line; (line = reader.readLine()) != null; ) {
				final String value = line.substring(Math.min(options.parserDefaultTrim(), line.length()));
				if (!options.skipEmptyLines() || !value.isBlank()) {
					log.add(new Line(log.size(), reader.lineNumber(), line, value));
				}
			}
		} catch (IOException e) {
			throw new IllegalArgumentException(e);
		}

		return log;
	}
}
