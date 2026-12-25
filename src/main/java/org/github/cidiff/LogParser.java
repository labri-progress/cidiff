package org.github.cidiff;

import org.github.cidiff.parsers.AutoLogParser;
import org.github.cidiff.parsers.DrainParser;
import org.github.cidiff.parsers.GithubLogParser;
import org.github.cidiff.parsers.TrimmingLogParser;

import java.util.List;
import java.util.function.Supplier;

/**
 * Abstract class for log parsers.
 * The parse method of log parsers must be stateless.
 */
public interface LogParser {

	List<Line> parse(String file, Options options);

	/** Parses the two logs to compare. Override it when the lines of a log depend on the other log. */
	default Pair<List<Line>> parse(String left, String right, Options options) {
		return Pair.of(parse(left, options), parse(right, options));
	}

	enum Type {
		AUTO(AutoLogParser::new),
		TRIMMING(TrimmingLogParser::new),
		GITHUB(GithubLogParser::new),
		DRAIN(() -> {
			Drain.INSTANCE = new Drain();
			return new DrainParser(Drain.INSTANCE);
		});

		private final Supplier<LogParser> constructor;

		Type(Supplier<LogParser> constructor) {
			this.constructor = constructor;
		}

		public LogParser construct() {
			return this.constructor.get();
		}
	}
}
