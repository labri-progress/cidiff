package org.github.cidiff.clients.tui;

import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Pair;
import org.github.cidiff.Utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Two logs side by side, one row per line, where the matching lines are on the same row.
 */
public final class AlignedLog {

	public enum Side {
		LEFT, RIGHT;

		Side other() {
			return this == LEFT ? RIGHT : LEFT;
		}
	}

	/** Offsets of the lines in each log, or -1 when there is no line on a side. */
	public record Row(int left, int right) {
		int line(Side side) {
			return side == Side.LEFT ? left : right;
		}
	}

	/** Consecutive rows or characters, without the end. */
	public record Range(int start, int end) {
		boolean contains(int position) {
			return start <= position && position < end;
		}

		int length() {
			return end - start;
		}
	}

	private static final int TAB_SIZE = 4;
	/** Colors and other terminal commands, which would garble the screen. */
	private static final Pattern ESCAPE_SEQUENCES = Pattern.compile("\u001B(\\[[0-?]*[ -/]*[@-~]|\\][^\u0007\u001B]*(\u0007|\u001B\\\\)?|[ -/]*[0-~])");
	private static final Pattern WORD = Pattern.compile("\\S+");

	public final List<Row> rows = new ArrayList<>();
	/** The groups of consecutive changed rows. A new one starts where a kind of change begins, for example at the first added line. */
	public final List<Range> hunks;
	/** The groups of consecutive added lines, which may be parts of the changes. */
	public final List<Range> additions;
	/** The groups of consecutive deleted lines, which may be parts of the changes. */
	public final List<Range> deletions;
	private final Pair<Log> logs;

	/** What is shown of a log. The arrays are indexed by the offset of the line. */
	private record Log(String[] texts, int[] lineNumbers, Action.Type[] types, int[] matches, int[] rows) {
		static Log of(List<Line> lines, List<Action> actions, Side side) {
			int size = lines.size();
			Log log = new Log(new String[size], new int[size], new Action.Type[size], new int[size], new int[size]);
			for (int i = 0; i < size; i++) {
				Action action = actions.get(i);
				Line match = side == Side.LEFT ? action.right() : action.left();
				log.texts[i] = printable(lines.get(i).value());
				log.lineNumbers[i] = lines.get(i).lineNumber();
				log.types[i] = action.type();
				log.matches[i] = match == null ? -1 : match.index();
			}
			return log;
		}
	}

	/** Reads everything it needs from the lines before aligning them, because it changes their index. */
	public AlignedLog(Pair<List<Line>> lines, Pair<List<Action>> actions) {
		logs = Pair.of(Log.of(lines.left(), actions.left(), Side.LEFT), Log.of(lines.right(), actions.right(), Side.RIGHT));
		Pair<List<Line>> aligned = Utils.alignLines(lines, actions).left();
		int left = 0;
		int right = 0;
		for (int row = 0; row < aligned.left().size(); row++) {
			// the lines added for the alignment are not in the logs
			boolean hasLeft = left < lines.left().size() && aligned.left().get(row) == lines.left().get(left);
			boolean hasRight = right < lines.right().size() && aligned.right().get(row) == lines.right().get(right);
			if (hasLeft)
				logs.left().rows[left] = row;
			if (hasRight)
				logs.right().rows[right] = row;
			rows.add(new Row(hasLeft ? left++ : -1, hasRight ? right++ : -1));
		}
		hunks = hunks();
		additions = groups(row -> type(row, Side.RIGHT) == Action.Type.ADDED);
		deletions = groups(row -> type(row, Side.LEFT) == Action.Type.DELETED);
	}

	private List<Range> hunks() {
		List<Range> hunks = new ArrayList<>();
		for (Range group : groups(this::isChanged)) {
			int start = group.start();
			for (int row = start + 1; row < group.end(); row++) {
				if (!kinds(row - 1).containsAll(kinds(row))) {
					hunks.add(new Range(start, row));
					start = row;
				}
			}
			hunks.add(new Range(start, group.end()));
		}
		return hunks;
	}

	/** The kinds of change on a row, which can have a deleted line facing an added one. */
	private Set<Action.Type> kinds(int row) {
		Set<Action.Type> kinds = EnumSet.of(type(row, Side.LEFT), type(row, Side.RIGHT));
		kinds.removeAll(EnumSet.of(Action.Type.UNCHANGED, Action.Type.NONE));
		if (kinds.remove(Action.Type.MOVED_UPDATED))
			kinds.add(Action.Type.MOVED_UNCHANGED);
		return kinds;
	}

	private List<Range> groups(IntPredicate isIn) {
		List<Range> groups = new ArrayList<>();
		int start = -1;
		for (int row = 0; row <= rows.size(); row++) {
			boolean in = row < rows.size() && isIn.test(row);
			if (in && start < 0)
				start = row;
			else if (!in && start >= 0) {
				groups.add(new Range(start, row));
				start = -1;
			}
		}
		return groups;
	}

	private Log log(Side side) {
		return side == Side.LEFT ? logs.left() : logs.right();
	}

	int size(Side side) {
		return log(side).texts.length;
	}

	public boolean hasLine(int row, Side side) {
		return rows.get(row).line(side) >= 0;
	}

	/** The text of a line, with only printable characters, or an empty string when there is no line. */
	public String text(int row, Side side) {
		return hasLine(row, side) ? log(side).texts[rows.get(row).line(side)] : "";
	}

	public int lineNumber(int row, Side side) {
		return log(side).lineNumbers[rows.get(row).line(side)];
	}

	/** The highest line number of a log. */
	int lastLineNumber(Side side) {
		int[] numbers = log(side).lineNumbers;
		return numbers.length == 0 ? 0 : numbers[numbers.length - 1];
	}

	/** The type of the action on a line, or {@code NONE} when there is no line. */
	public Action.Type type(int row, Side side) {
		return hasLine(row, side) ? log(side).types[rows.get(row).line(side)] : Action.Type.NONE;
	}

	boolean isChanged(int row) {
		return Arrays.stream(Side.values())
				.anyMatch(side -> !type(row, side).isIn(Action.Type.UNCHANGED, Action.Type.NONE));
	}

	public long count(Side side, Action.Type... types) {
		return Arrays.stream(log(side).types).filter(type -> type.isIn(types)).count();
	}

	/** The row of the line matching this one on the other side, or -1. */
	public int matchingRow(int row, Side side) {
		int match = hasLine(row, side) ? log(side).matches[rows.get(row).line(side)] : -1;
		return match < 0 ? -1 : log(side.other()).rows[match];
	}

	/** The words of an updated line that are not in the matching line. */
	public List<Range> changedWords(int row, Side side) {
		int match = matchingRow(row, side);
		if (match < 0 || !type(row, side).isIn(Action.Type.UPDATED, Action.Type.MOVED_UPDATED))
			return List.of();
		String text = text(row, side);
		String otherText = text(match, side.other());
		List<Range> words = words(text);
		List<Range> others = words(otherText);
		// with as many words they are compared one by one, else what surrounds the change is left out
		boolean sameSize = words.size() == others.size();
		int start = 0;
		int end = words.size();
		if (!sameSize) {
			int shortest = Math.min(words.size(), others.size());
			while (start < shortest && sameWord(text, words.get(start), otherText, others.get(start)))
				start++;
			int kept = 0;
			while (kept < shortest - start && sameWord(text, words.get(words.size() - 1 - kept), otherText, others.get(others.size() - 1 - kept)))
				kept++;
			end -= kept;
		}
		List<Range> changed = new ArrayList<>();
		for (int i = start; i < end; i++) {
			if (!sameSize || !sameWord(text, words.get(i), otherText, others.get(i)))
				changed.add(words.get(i));
		}
		return changed;
	}

	private static List<Range> words(String text) {
		return WORD.matcher(text).results().map(word -> new Range(word.start(), word.end())).toList();
	}

	private static boolean sameWord(String text, Range word, String otherText, Range other) {
		return word.length() == other.length() && text.regionMatches(word.start(), otherText, other.start(), word.length());
	}

	/** Removes what a terminal would interpret, and replaces the tabs. */
	static String printable(String value) {
		Matcher matcher = ESCAPE_SEQUENCES.matcher(value);
		String text = value.indexOf('\u001B') < 0 ? value : matcher.replaceAll("");
		if (text.chars().noneMatch(Character::isISOControl))
			return text;
		StringBuilder printable = new StringBuilder();
		text.chars().forEach(c -> {
			if (c == '\t')
				printable.repeat(' ', TAB_SIZE - printable.length() % TAB_SIZE);
			else if (!Character.isISOControl(c))
				printable.append((char) c);
		});
		return printable.toString();
	}
}
