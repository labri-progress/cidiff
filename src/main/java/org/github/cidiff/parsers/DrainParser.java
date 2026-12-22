package org.github.cidiff.parsers;

import java.util.Arrays;
import java.util.List;

import org.github.cidiff.Drain;
import org.github.cidiff.Line;
import org.github.cidiff.LogParser;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;
import org.github.cidiff.Utils;

/**
 * Parse the log by removing the timestamp at the beginning and the ansi color codes.
 * The parser then apply the Drain log parser and replace each line by their inferred pattern.
 */
public class DrainParser implements LogParser {
	public final Drain internal;

	public DrainParser(Drain internal) {
		this.internal = internal;
	}

	@Override
	public List<Line> parse(String file, Options options) {
		final List<Line> lines = new GithubLogParser().parse(file, options);
		this.learn(lines);
		return this.toTemplates(lines);
	}

	/** Learns the templates from both logs before replacing the lines, otherwise the first log misses those of the second one. */
	@Override
	public Pair<List<Line>> parse(String left, String right, Options options) {
		final List<Line> leftLines = new GithubLogParser().parse(left, options);
		final List<Line> rightLines = new GithubLogParser().parse(right, options);
		this.learn(leftLines);
		this.learn(rightLines);
		return Pair.of(this.toTemplates(leftLines), this.toTemplates(rightLines));
	}

	private void learn(List<Line> lines) {
		this.internal.parse(lines.stream().map(Line::value).toList());
	}

	private List<Line> toTemplates(List<Line> lines) {
		return lines.stream()
				.map(line -> new A(line, this.internal.treeSearch(this.internal.rootNode, Arrays.asList(Utils.split(line)))))
				.map(a -> {
					if (a.cluster == null) {
						return new B(a.origin, a.origin.value());
					} else {
						return new B(a.origin, String.join(" ", a.cluster.logTemplate));
					}
				})
				.map(b -> new Line(b.origin.index(), b.origin.lineNumber(), b.origin.raw(), b.template))
				.toList();
	}

	private record A(Line origin, Drain.LogCluster cluster) {

	}

	private record B(Line origin, String template) {

	}

}
