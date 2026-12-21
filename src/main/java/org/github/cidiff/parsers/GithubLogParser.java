package org.github.cidiff.parsers;

import org.github.cidiff.Line;
import org.github.cidiff.LogParser;
import org.github.cidiff.Options;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Removes timestamps at the beginning (if present) and ansi color codes.
 */
public final class GithubLogParser implements LogParser {

	public static final Pattern TIMESTAMP_AND_CONTENT_REGEXP = Pattern
			.compile("(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}.\\d{7}Z ?)?(.*)", Pattern.DOTALL);
	public static final Pattern ANSI_COLOR_REGEXP = Pattern.compile("\\e?\\[(\\d\\d?)?(;\\d\\d?)*m");

	public List<Line> parse(String file, Options options) {
		final List<Line> log = new ArrayList<>();
		try (LogLineReader reader = new LogLineReader(file)) {
			boolean firstRecord = true;
			for (String line; (line = reader.readLine()) != null;) {
				Matcher m = TIMESTAMP_AND_CONTENT_REGEXP.matcher(line);
				if (firstRecord && line.startsWith("\uFEFF")) {
					m.region(1, line.length());
				}
				firstRecord = false;
				if (m.matches()) {
					String content = ANSI_COLOR_REGEXP.matcher(m.group(2)).replaceAll("");
					if (!options.skipEmptyLines() || !content.isBlank()) {
						log.add(new Line(log.size(), reader.lineNumber(), line, content));
					}
				}
			}
		} catch (IOException e) {
			throw new IllegalArgumentException(e);
		}

		return log;
	}
}
