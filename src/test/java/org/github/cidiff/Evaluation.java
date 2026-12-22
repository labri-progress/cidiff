package org.github.cidiff;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Measures how well the added lines match the annotated error lines, like the accuracy study of the paper.
 * Run it with {@code ./gradlew evaluate}.
 */
public final class Evaluation {

	private static final Path DATA = Path.of("data", "annotated");

	/** The precision and the recall are the means of the values of each pair. */
	record Result(int pairs, int addedLines, double precision, double recall) {
	}

	private Evaluation() {
	}

	/** Compares the default options to the ones given on the command line, if any. */
	public static void main(String[] args) throws IOException {
		print("default", run(options(new Properties())));
		if (args.length > 0) {
			// the parser of the options skips the paths of the logs
			String[] all = Stream.concat(Stream.of("", ""), Stream.of(args)).toArray(String[]::new);
			print(String.join(" ", args), run(options(CiDiff.parseOptions(all))));
		}
	}

	/** The annotations are indexes of lines without timestamp, so the default parser cannot be used. */
	static Options options(Properties properties) {
		Properties all = new Properties();
		all.setProperty(Options.PARSER.name(), LogParser.Type.GITHUB.name());
		all.putAll(properties);
		return Options.from(all);
	}

	static Result run(Options options) throws IOException {
		Map<String, Set<Integer>> annotations = annotations();
		int addedLines = 0;
		double precision = 0;
		double recall = 0;
		for (Map.Entry<String, Set<Integer>> pair : annotations.entrySet()) {
			Set<Integer> added = addedLines(DATA.resolve(pair.getKey()), options);
			Set<Integer> found = new HashSet<>(added);
			found.retainAll(pair.getValue());
			addedLines += added.size();
			precision += added.isEmpty() ? 0 : (double) found.size() / added.size();
			recall += (double) found.size() / pair.getValue().size();
		}
		return new Result(annotations.size(), addedLines, precision / annotations.size(), recall / annotations.size());
	}

	private static Map<String, Set<Integer>> annotations() throws IOException {
		try (Stream<String> rows = Files.lines(DATA.resolve("annotations.csv"))) {
			return rows.skip(1).map(row -> row.split(",")).collect(Collectors.groupingBy(row -> row[0], TreeMap::new,
					Collectors.mapping(row -> Integer.parseInt(row[2]), Collectors.toSet())));
		}
	}

	private static Set<Integer> addedLines(Path pair, Options options) {
		LogParser parser = options.parser().construct();
		List<Line> left = parser.parse(pair.resolve("success.log").toString(), options);
		List<Line> right = parser.parse(pair.resolve("failure.log").toString(), options);
		Set<Integer> added = options.algorithm().construct().diff(left, right, options).right().stream()
				.filter(action -> action.type() == Action.Type.ADDED)
				.map(action -> action.right().index())
				.collect(Collectors.toSet());
		Utils.resetCache();
		return added;
	}

	private static void print(String name, Result result) {
		System.out.printf(Locale.ROOT, "precision %.3f  recall %.3f  added lines %6d  pairs %d  (%s)%n",
				result.precision(), result.recall(), result.addedLines(), result.pairs(), name);
	}
}
