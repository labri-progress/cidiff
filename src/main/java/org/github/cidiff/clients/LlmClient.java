package org.github.cidiff.clients;

import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;
import org.github.cidiff.clients.tui.AlignedLog;
import org.github.cidiff.clients.tui.AlignedLog.Range;
import org.github.cidiff.clients.tui.AlignedLog.Side;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Prints the changes for a language model: a header that explains the format, then the changes with some context.
 * When the report is longer than the limit, the lines that explain a failure the least are left out.
 */
public final class LlmClient extends AbstractDiffClient {

	private static final int CONTEXT = 3;
	/** Longer groups of deleted lines are shortened. They are often the steps that did not run after the failure. */
	private static final int MAX_DELETED = 5;
	private static final int MAX_LINE_LENGTH = 500;
	private static final Pattern DIGITS = Pattern.compile("\\d+([.,]\\d+)*");

	private enum Kind { ADDED, DELETED, UPDATED, MOVED, UNCHANGED }

	/** What often appears in the message of a failure. */
	private static final Pattern FAILURE = Pattern.compile("error|fail|fatal|exception|panic|traceback|cannot|can't|could not|unable|undefined"
			+ "|unresolved|not found|no such|denied|refused|invalid|timed out|timeout|killed|abort|expected|went wrong", Pattern.CASE_INSENSITIVE);
	/** The lines kept with a failure, because its details are often below. */
	private static final int LINES_BEFORE_FAILURE = 5;
	private static final int LINES_AFTER_FAILURE = 10;
	/** Lines with the same text, apart from numbers and identifiers, are noise after this many times. */
	private static final int MAX_REPEATED = 2;
	private static final Pattern IDENTIFIERS = Pattern.compile("[0-9a-fA-F]{7,}|\\d+");

	/** How much a line helps to explain a failure, from the most useful to the least. */
	private enum Rank { FAILURE, ADDED, ADDED_CONTEXT, REPEATED, DELETED, DELETED_CONTEXT, UPDATED, HIDDEN }

	/**
	 * What is printed for a line of a log. A row has two of them when a deleted line faces an added one.
	 *
	 * @param isNewFailure whether an updated line became the message of a failure, such as a test that passed before
	 */
	private record Entry(Kind kind, String text, boolean isNewFailure) {

		Entry(Kind kind, String text) {
			this(kind, text, false);
		}

	}

	public LlmClient(Pair<List<Line>> lines, Pair<List<Action>> actions) {
		super(lines, actions);
	}

	@Override
	public void execute(Options options) {
		System.out.print(report(options.llmLimit()));
	}

	String report(int limit) {
		AlignedLog log = new AlignedLog(lines, actions);
		List<Entry> entries = entries(log);
		String header = header(log);
		if (entries.stream().allMatch(entry -> entry.kind == Kind.UNCHANGED))
			return header + "\nNo changes.\n";
		Rank[] ranks = ranks(entries);
		List<Integer> order = order(ranks);
		String report = header + "\n" + body(entries, order, order.size());
		if (limit <= 0 || report.length() <= limit)
			return report;
		header += "Shortened to stay under " + limit + " characters, the lines that look the least useful are left out. Change the limit with --limit.\n\n";
		int fits = 0;
		int tooLong = order.size();
		while (tooLong - fits > 1) {
			int middle = (fits + tooLong) / 2;
			if (header.length() + body(entries, order, middle).length() <= limit)
				fits = middle;
			else
				tooLong = middle;
		}
		return header + body(entries, order, fits);
	}

	/**
	 * The lines of the failing log that explain the failure the best, or its last added lines when none stands out.
	 * Each one starts with its line number, and "..." replaces the lines between them.
	 */
	public List<String> failureLines(int max) {
		AlignedLog log = new AlignedLog(lines, actions);
		List<Entry> entries = entries(log);
		Rank[] ranks = ranks(entries);
		Rank best = Arrays.asList(ranks).contains(Rank.FAILURE) ? Rank.FAILURE : Rank.ADDED;
		List<Integer> shown = order(ranks).stream().filter(i -> ranks[i] == best).limit(max).sorted().toList();
		Map<Integer, String> texts = new HashMap<>();
		for (int row = 0; row < log.rows.size(); row++) {
			if (log.hasLine(row, Side.RIGHT))
				texts.put(log.lineNumber(row, Side.RIGHT), line(log, row, Side.RIGHT));
		}
		List<String> failure = new ArrayList<>();
		int last = -1;
		for (int i : shown) {
			if (last >= 0 && i > last + 1)
				failure.add("...");
			String text = entries.get(i).text;
			failure.add(texts.get(Integer.parseInt(text.substring(2, text.indexOf(' ', 2)))));
			last = i;
		}
		return failure;
	}

	private String header(AlignedLog log) {
		return "CI log diff: " + (files == null ? "right log" : files.right()) + " (failing) compared with "
				+ (files == null ? "left log" : files.left()) + " (passing)\n"
				+ log.count(Side.RIGHT, Action.Type.ADDED) + " added, "
				+ log.count(Side.LEFT, Action.Type.DELETED) + " deleted, "
				+ log.count(Side.LEFT, Action.Type.UPDATED) + " updated, "
				+ log.count(Side.LEFT, Action.Type.MOVED_UNCHANGED, Action.Type.MOVED_UPDATED) + " moved lines\n"
				+ "+ only in the failing log, - only in the passing log, ~ updated {old => new}, > moved\n"
				+ "Line numbers refer to the failing log, except for - lines.\n";
	}

	/** Lists the lines in order, with the deleted lines of a group before the added ones they face. */
	private static List<Entry> entries(AlignedLog log) {
		List<Entry> entries = new ArrayList<>();
		List<Entry> added = new ArrayList<>();
		for (int row = 0; row < log.rows.size(); row++) {
			boolean isDeleted = log.type(row, Side.LEFT) == Action.Type.DELETED;
			boolean isAdded = log.type(row, Side.RIGHT) == Action.Type.ADDED;
			if (isDeleted)
				entries.add(new Entry(Kind.DELETED, "- " + line(log, row, Side.LEFT)));
			if (isAdded)
				added.add(new Entry(Kind.ADDED, "+ " + line(log, row, Side.RIGHT)));
			if (isDeleted || isAdded)
				continue;
			entries.addAll(added);
			added.clear();
			switch (log.type(row, Side.RIGHT)) {
				case UNCHANGED -> entries.add(new Entry(Kind.UNCHANGED, "  " + line(log, row, Side.RIGHT)));
				case UPDATED -> entries.add(new Entry(Kind.UPDATED, "~ " + log.lineNumber(row, Side.RIGHT) + " " + shorten(updated(log, row)), isNewFailure(log, row)));
				case MOVED_UNCHANGED, MOVED_UPDATED -> entries.add(new Entry(Kind.MOVED, "> " + log.lineNumber(row, Side.RIGHT)
						+ " (was " + log.lineNumber(log.matchingRow(row, Side.RIGHT), Side.LEFT) + ") " + shorten(updated(log, row))));
				default -> { }  // the old place of a moved line, which is shown at its new place
			}
		}
		entries.addAll(added);
		return withoutProgress(entries);
	}

	/** Keeps the last step of a progress bar, which rewrites the same line of the log with other numbers. */
	private static List<Entry> withoutProgress(List<Entry> entries) {
		List<Entry> kept = new ArrayList<>();
		String last = null;
		for (Entry entry : entries) {
			// the line number stays, because it comes before the first space after the marker
			int text = entry.text.indexOf(' ', 2) + 1;
			String shape = entry.text.substring(0, text) + DIGITS.matcher(entry.text.substring(text)).replaceAll("0");
			if (shape.equals(last))
				kept.removeLast();
			kept.add(entry);
			last = shape;
		}
		return kept;
	}

	private static String line(AlignedLog log, int row, Side side) {
		return log.lineNumber(row, side) + " " + shorten(log.text(row, side));
	}

	private static String shorten(String text) {
		if (text.length() <= MAX_LINE_LENGTH)
			return text;
		int end = Character.isHighSurrogate(text.charAt(MAX_LINE_LENGTH - 1)) ? MAX_LINE_LENGTH - 1 : MAX_LINE_LENGTH;
		return text.substring(0, end) + "... (" + (text.length() - end) + " more characters)";
	}

	/** Tells whether the new words of an updated line are about a failure, when its old text was not. */
	private static boolean isNewFailure(AlignedLog log, int row) {
		String text = log.text(row, Side.RIGHT);
		return !FAILURE.matcher(log.text(log.matchingRow(row, Side.RIGHT), Side.LEFT)).find()
				&& log.changedWords(row, Side.RIGHT).stream().anyMatch(word -> FAILURE.matcher(text.substring(word.start(), word.end())).find());
	}

	/** The new text of a line, with what changed written {old => new}. */
	private static String updated(AlignedLog log, int row) {
		String text = log.text(row, Side.RIGHT);
		int oldRow = log.matchingRow(row, Side.RIGHT);
		String oldText = log.text(oldRow, Side.LEFT);
		List<Range> words = log.changedWords(row, Side.RIGHT);
		List<Range> oldWords = log.changedWords(oldRow, Side.LEFT);
		if (words.isEmpty() && oldWords.isEmpty())
			return text;
		if (words.isEmpty() || oldWords.isEmpty())
			return "{" + oldText + " => " + text + "}";
		if (words.size() != oldWords.size()) {
			words = List.of(new Range(words.getFirst().start(), words.getLast().end()));
			oldWords = List.of(new Range(oldWords.getFirst().start(), oldWords.getLast().end()));
		}
		StringBuilder updated = new StringBuilder();
		int last = 0;
		for (int i = 0; i < words.size(); i++) {
			Range word = words.get(i);
			Range oldWord = oldWords.get(i);
			updated.append(text, last, word.start()).append('{').append(oldText, oldWord.start(), oldWord.end())
					.append(" => ").append(text, word.start(), word.end()).append('}');
			last = word.end();
		}
		return updated.append(text.substring(last)).toString();
	}

	/** The lines to show, the most useful first. The end of a log comes before its beginning, because a failure stops it. */
	private static List<Integer> order(Rank[] ranks) {
		return IntStream.range(0, ranks.length).boxed()
				.filter(i -> ranks[i] != Rank.HIDDEN)
				.sorted(Comparator.comparing((Integer i) -> ranks[i]).thenComparing(Comparator.reverseOrder()))
				.toList();
	}

	/** Prints the first lines of the given order, at their place in the log, with the number of lines hidden between them. */
	private static String body(List<Entry> entries, List<Integer> order, int count) {
		boolean[] shown = new boolean[entries.size()];
		order.subList(0, count).forEach(i -> shown[i] = true);
		List<String> body = new ArrayList<>();
		Map<Kind, Integer> hidden = new EnumMap<>(Kind.class);
		for (int i = 0; i < shown.length; i++) {
			if (shown[i]) {
				addHidden(body, hidden);
				body.add(entries.get(i).text);
			} else
				hidden.merge(entries.get(i).kind, 1, Integer::sum);
		}
		addHidden(body, hidden);
		return String.join("\n", body) + "\n";
	}

	private static void addHidden(List<String> body, Map<Kind, Integer> hidden) {
		if (hidden.isEmpty())
			return;
		StringJoiner counts = new StringJoiner(", ", "... ", "");
		hidden.forEach((kind, count) -> counts.add(count + " " + kind.name().toLowerCase()));
		int total = hidden.values().stream().mapToInt(Integer::intValue).sum();
		body.add(counts + (total == 1 ? " line" : " lines"));
		hidden.clear();
	}

	private static Rank[] ranks(List<Entry> entries) {
		int size = entries.size();
		Rank[] ranks = new Rank[size];
		Arrays.fill(ranks, Rank.HIDDEN);
		int start = 0;
		while (start < size) {
			Kind kind = entries.get(start).kind;
			int end = start + 1;
			while (end < size && entries.get(end).kind == kind)
				end++;
			for (int i = start; i < end; i++) {
				switch (kind) {
					case ADDED -> ranks[i] = Rank.ADDED;
					case UPDATED, MOVED -> ranks[i] = Rank.UPDATED;
					case DELETED -> {
						if (end - start <= MAX_DELETED || i < start + 2 || i == end - 1)
							ranks[i] = Rank.DELETED;
					}
					case UNCHANGED -> { }  // only shown around the other ones
				}
			}
			// the updated and moved lines are too many to have a context
			if (kind == Kind.ADDED || kind == Kind.DELETED) {
				for (int i = Math.max(0, start - CONTEXT); i < Math.min(size, end + CONTEXT); i++) {
					if (entries.get(i).kind == Kind.UNCHANGED)
						raise(ranks, i, kind == Kind.ADDED ? Rank.ADDED_CONTEXT : Rank.DELETED_CONTEXT);
				}
			}
			start = end;
		}
		Map<String, Integer> repeated = new HashMap<>();
		boolean[] isNoise = new boolean[size];
		for (int i = 0; i < size; i++) {
			if (ranks[i] == Rank.ADDED) {
				String text = message(entries.get(i));
				isNoise[i] = text.startsWith("##[debug]")
						|| repeated.merge(IDENTIFIERS.matcher(text).replaceAll("0"), 1, Integer::sum) > MAX_REPEATED;
			}
		}
		for (int i = 0; i < size; i++) {
			Entry entry = entries.get(i);
			if (entry.isNewFailure)
				raise(ranks, i, Rank.FAILURE);
			if (entry.isNewFailure || entry.kind == Kind.ADDED && !isNoise[i] && FAILURE.matcher(message(entry)).find()) {
				for (int j = Math.max(0, i - LINES_BEFORE_FAILURE); j <= Math.min(size - 1, i + LINES_AFTER_FAILURE); j++) {
					if (entries.get(j).kind == Kind.ADDED)
						raise(ranks, j, Rank.FAILURE);
				}
			}
		}
		for (int i = 0; i < size; i++) {
			if (isNoise[i])
				ranks[i] = Rank.REPEATED;
		}
		return ranks;
	}

	private static void raise(Rank[] ranks, int index, Rank rank) {
		if (rank.compareTo(ranks[index]) < 0)
			ranks[index] = rank;
	}

	/** The text of a line, without the marker and the line number. */
	private static String message(Entry entry) {
		return entry.text.substring(entry.text.indexOf(' ', 2) + 1);
	}
}
