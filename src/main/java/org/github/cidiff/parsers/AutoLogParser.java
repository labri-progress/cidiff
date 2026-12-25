package org.github.cidiff.parsers;

import org.github.cidiff.Line;
import org.github.cidiff.LogParser;
import org.github.cidiff.Options;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Removes the timestamps that the usual CI services add at the start of the lines, and the terminal codes.
 * The formats are precise enough to try them on every line, without looking for the service first.
 */
public final class AutoLogParser implements LogParser {

	private static final String DATE_TIME = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}";
	private static final Pattern TIMESTAMP = Pattern.compile("^\uFEFF?(?:"
			// GitHub Actions, after the names of the job and of the step in the logs of "gh run view --log"
			+ "(?:[^\t]*\t[^\t]*\t\uFEFF?)?" + DATE_TIME + "\\.\\d{7}Z ?"
			// GitLab: then the number of the stream, O for the output or E for the errors, and + when the line continues the previous one
			+ "|" + DATE_TIME + "\\.\\d{6}Z [0-9a-f]{2}[OE][ +]?"
			// Jenkins, with the Timestamper plugin
			+ "|\\[" + DATE_TIME + "\\.\\d{3}Z] ?"
			+ ")");
	/** The colors, with or without the escape character, and the other codes such as the ones that clear a line. */
	static final Pattern TERMINAL_CODE = Pattern.compile("\\e\\[[0-9;]*[A-Za-z]|" + GithubLogParser.ANSI_COLOR_REGEXP.pattern());

	@Override
	public List<Line> parse(String file, Options options) {
		List<Line> log = new ArrayList<>();
		try (LogLineReader reader = new LogLineReader(file)) {
			for (String line; (line = reader.readLine()) != null; ) {
				String value = TERMINAL_CODE.matcher(TIMESTAMP.matcher(line).replaceFirst("")).replaceAll("");
				if (!options.skipEmptyLines() || !value.isBlank())
					log.add(new Line(log.size(), reader.lineNumber(), line, value));
			}
		} catch (IOException e) {
			throw new IllegalArgumentException(e);
		}
		return log;
	}
}
