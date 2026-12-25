package org.github.cidiff.clients.tui;

import dev.tamboui.buffer.Buffer;
import dev.tamboui.layout.Rect;
import dev.tamboui.style.Color;
import dev.tamboui.style.Style;
import dev.tamboui.terminal.Frame;
import dev.tamboui.text.CharWidth;
import dev.tamboui.text.CharWidth.TruncatePosition;
import dev.tamboui.tui.event.KeyCode;
import dev.tamboui.tui.event.KeyEvent;
import org.github.cidiff.Action;
import org.github.cidiff.Pair;
import org.github.cidiff.clients.tui.AlignedLog.Range;
import org.github.cidiff.clients.tui.AlignedLog.Side;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The screen of the terminal client: both logs side by side, or one at a time in a narrow terminal, with their names
 * above and a status line below.
 */
final class DiffScreen {

	private static final int MIN_SPLIT_WIDTH = 100;
	private static final int HORIZONTAL_STEP = 8;
	private static final Style BAR = Style.EMPTY.reversed();
	private static final Style DISCREET = Style.EMPTY.dim();
	private static final Style MATCH = Style.EMPTY.reversed();

	private final AlignedLog log;
	private final Folds folds;
	private final Pair<String> names;
	private final int longestText;
	/** The current row. */
	private int cursor;
	/** Whether a key has moved the current row. Until then, the previous change is searched from the end. */
	private boolean moved;
	/** The first displayed item. */
	private int top;
	/** The first displayed column. */
	private int left;
	/** The first displayed column of the current row, when it is further, to show a change without moving the other rows. */
	private int cursorLeft;
	/** The side shown in a narrow terminal, and the first one to look at for a move. */
	private Side side = Side.RIGHT;
	/** The text being typed, or null. */
	private StringBuilder input;
	/** The text to highlight, or null. */
	private Pattern search;
	/** What the last key could not do, or an empty string. */
	private String message = "";
	// size of the text areas in the last frame, to scroll by page and to reveal a change
	private int height = 1;
	private int width = 1;
	private boolean split = true;

	DiffScreen(AlignedLog log, Pair<String> names) {
		this.log = log;
		this.names = names;
		this.folds = new Folds(log.rows.size(), log.hunks);
		int longest = 0;
		for (int row = 0; row < log.rows.size(); row++)
			longest = Math.max(longest, Math.max(log.text(row, Side.LEFT).length(), log.text(row, Side.RIGHT).length()));
		this.longestText = longest;
	}

	/** Applies a key, and tells whether the application goes on. */
	boolean handle(KeyEvent key) {
		message = "";
		if (key.isCtrlC())
			return false;
		if (input != null) {
			type(key);
			return true;
		}
		if (key.isChar('q'))
			return false;
		if (log.rows.isEmpty())
			return true;
		if (key.isChar('c'))
			visitGroup(log.hunks, 1, "change");
		else if (key.isChar('C'))
			visitGroup(log.hunks, -1, "change");
		else if (key.isChar('a'))
			visitGroup(log.additions, 1, Side.RIGHT, "added line");
		else if (key.isChar('A'))
			visitGroup(log.additions, -1, Side.RIGHT, "added line");
		else if (key.isChar('d'))
			visitGroup(log.deletions, 1, Side.LEFT, "deleted line");
		else if (key.isChar('D'))
			visitGroup(log.deletions, -1, Side.LEFT, "deleted line");
		else if (key.isChar('m'))
			followMove();
		else if (key.isChar('/'))
			input = new StringBuilder();
		else if (key.isChar('s'))
			visitMatch(1);
		else if (key.isChar('S'))
			visitMatch(-1);
		else if (key.isKey(KeyCode.ESCAPE))
			search = null;
		else if (key.isKey(KeyCode.ENTER))
			toggleFold();
		else if (key.isChar('f'))
			toggleAllFolds();
		else if (key.isKey(KeyCode.TAB))
			side = side.other();
		else if (key.isUp() || key.isChar('k'))
			moveBy(-1);
		else if (key.isDown() || key.isChar('j'))
			moveBy(1);
		else if (key.isPageUp())
			moveBy(-height);
		else if (key.isPageDown() || key.isChar(' '))
			moveBy(height);
		else if (key.isHome() || key.isChar('g'))
			moveBy(-folds.size());
		else if (key.isEnd() || key.isChar('G'))
			moveBy(folds.size());
		else if (key.isLeft() || key.isChar('h'))
			scrollSideways(-HORIZONTAL_STEP);
		else if (key.isRight() || key.isChar('l'))
			scrollSideways(HORIZONTAL_STEP);
		return true;
	}

	private void type(KeyEvent key) {
		if (key.isKey(KeyCode.ESCAPE))
			input = null;
		else if (key.isKey(KeyCode.ENTER)) {
			if (!input.isEmpty()) {
				search = Pattern.compile(Pattern.quote(input.toString()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
				// the current line may be the first match
				if (!matches(cursor) || folds.closedAt(cursor) != null)
					visitMatch(1);
			}
			input = null;
		} else if (key.isKey(KeyCode.BACKSPACE)) {
			if (!input.isEmpty())
				input.setLength(input.offsetByCodePoints(input.length(), -1));
		} else if (key.isKey(KeyCode.CHAR) && !key.hasCtrl() && !key.hasAlt())
			input.append(key.string());
	}

	/** Scrolls all the rows, from where the current one is. */
	private void scrollSideways(int columns) {
		left = Math.clamp((long) leftOf(cursor) + columns, 0, Math.max(0, longestText - 1));
		cursorLeft = 0;
	}

	private int leftOf(int row) {
		return row == cursor ? Math.max(left, cursorLeft) : left;
	}

	private void moveBy(int count) {
		int item = Math.clamp((long) folds.itemOf(cursor) + count, 0, folds.size() - 1);
		cursorLeft = 0;
		cursor = folds.rowAt(item);
		moved = true;
	}

	/** Moves to a row that may be far away, and shows what is before it. */
	private void visit(int row) {
		folds.reveal(row);
		cursor = row;
		moved = true;
		cursorLeft = 0;
		int item = folds.itemOf(row);
		if (item < top || item >= top + height)
			top = item - height / 3;
		if (!log.hasLine(row, side))
			side = side.other();
	}

	/** Moves to the closest group of lines that are only on one side, and shows this side. */
	private void visitGroup(List<Range> groups, int step, Side only, String name) {
		if (visitGroup(groups, step, name))
			side = only;
	}

	/** Moves to the closest group of rows in a direction, and tells whether there is one. */
	private boolean visitGroup(List<Range> groups, int step, String name) {
		int from = step < 0 && !moved ? log.rows.size() : cursor;
		int target = -1;
		for (Range group : groups) {
			if (step > 0 && group.start() > from) {
				target = group.start();
				break;
			}
			if (step < 0 && group.start() < from)
				target = group.start();
		}
		if (target < 0) {
			message = groups.isEmpty() ? "no " + name : "no " + name + (step > 0 ? " below" : " above");
			return false;
		}
		visit(target);
		List<Range> words = log.changedWords(target, side);
		if (!words.isEmpty())
			show(words.getFirst(), log.text(target, side));
		return true;
	}

	private void followMove() {
		Side from = log.type(cursor, side).isIn(Action.Type.MOVED_UNCHANGED, Action.Type.MOVED_UPDATED) ? side : side.other();
		if (folds.closedAt(cursor) != null || !log.type(cursor, from).isIn(Action.Type.MOVED_UNCHANGED, Action.Type.MOVED_UPDATED)) {
			message = "not a moved line";
			return;
		}
		int row = log.matchingRow(cursor, from);
		side = from.other();
		visit(row);
	}

	private void visitMatch(int step) {
		if (search == null) {
			message = "nothing to search, type / first";
			return;
		}
		int size = log.rows.size();
		// a closed fold is searched from its first row, which may match
		int start = step > 0 && folds.closedAt(cursor) != null ? cursor - 1 : cursor;
		for (int i = 1; i <= size; i++) {
			int row = Math.floorMod(start + i * step, size);
			if (matches(row)) {
				visit(row);
				if (!find(log.text(row, side)))
					side = side.other();
				Matcher matcher = search.matcher(log.text(row, side));
				if (matcher.find())
					show(new Range(matcher.start(), matcher.end()), log.text(row, side));
				return;
			}
		}
		message = "not found";
	}

	private boolean matches(int row) {
		return find(log.text(row, Side.LEFT)) || find(log.text(row, Side.RIGHT));
	}

	private boolean find(String text) {
		return search.matcher(text).find();
	}

	/** Shifts the current row only as far as needed to show a part of its text, or its beginning when it is long. */
	private void show(Range part, String text) {
		int start = CharWidth.of(text.substring(0, part.start()));
		int end = start + CharWidth.of(text.substring(part.start(), part.end()));
		if (start < left)
			left = start;
		cursorLeft = Math.max(0, Math.min(start, end - width));
	}

	private void toggleFold() {
		folds.toggle(cursor);
		cursor = folds.rowAt(folds.itemOf(cursor));
	}

	private void toggleAllFolds() {
		int offset = folds.itemOf(cursor) - top;
		folds.toggleAll();
		cursor = folds.rowAt(folds.itemOf(cursor));
		top = folds.itemOf(cursor) - offset;
	}

	void render(Frame frame) {
		Rect area = frame.area();
		if (area.height() < 3 || area.width() < 1)
			return;
		height = area.height() - 2;
		split = area.width() >= MIN_SPLIT_WIDTH;
		scrollToCursor();
		Buffer buffer = frame.buffer();
		if (split) {
			int half = (area.width() - 1) / 2;
			// the separator is drawn first, for the folds to cross it
			for (int y = 0; y <= height; y++)
				buffer.setString(half, y, "│", y == 0 ? BAR : DISCREET);
			renderPane(buffer, Side.LEFT, 0, half);
			renderPane(buffer, Side.RIGHT, half + 1, area.width() - half - 1);
		} else
			renderPane(buffer, side, 0, area.width());
		for (int y = 0; y < height && top + y < folds.size(); y++) {
			Range fold = folds.closedAt(folds.rowAt(top + y));
			if (fold != null)
				renderFold(buffer, y + 1, area.width(), fold);
		}
		renderBar(buffer, 0, area.height() - 1, area.width(), status(), TruncatePosition.END);
	}

	private void scrollToCursor() {
		if (folds.size() == 0)
			return;
		int item = folds.itemOf(cursor);
		top = Math.clamp(top, Math.max(0, item - height + 1), item);
		// the terminal may have grown since the last frame
		top = Math.max(0, Math.min(top, folds.size() - height));
	}

	private void renderPane(Buffer buffer, Side paneSide, int x, int paneWidth) {
		// the end of a path, with the name of the file, matters the most
		renderBar(buffer, x, 0, paneWidth, paneSide == Side.LEFT ? names.left() : names.right(), TruncatePosition.START);
		int digits = String.valueOf(log.lastLineNumber(paneSide)).length();
		int gutter = digits + 3;
		width = Math.max(1, paneWidth - gutter);
		// a buffer of its own clips the lines on both sides
		Buffer pane = Buffer.empty(new Rect(0, 0, width, height));
		for (int y = 0; y < height && top + y < folds.size(); y++) {
			int row = folds.rowAt(top + y);
			if (folds.closedAt(row) != null)
				continue;
			boolean hasLine = log.hasLine(row, paneSide);
			String number = hasLine ? String.valueOf(log.lineNumber(row, paneSide)) : "";
			Action.Type type = log.type(row, paneSide);
			String numberCell = " ".repeat(digits - number.length()) + number;
			if (gutter < paneWidth) {
				buffer.setString(x, y + 1, numberCell, row == cursor ? BAR : DISCREET);
				buffer.setString(x + digits + 1, y + 1, marker(type), style(type));
				if (hasLine && leftOf(row) > 0)
					buffer.setString(x + digits + 2, y + 1, "‹", DISCREET);
			}
			if (hasLine)
				renderLine(pane, y, row, paneSide);
		}
		if (gutter < paneWidth)
			buffer.merge(pane, x + gutter, 1);
	}

	private void renderLine(Buffer pane, int y, int row, Side lineSide) {
		String text = log.text(row, lineSide);
		int first = leftOf(row);
		// some lines are huge, and a character rarely takes less than a column
		int visible = Math.min(text.length(), 2 * (first + width));
		Action.Type type = log.type(row, lineSide);
		Style[] styles = new Style[visible];
		Arrays.fill(styles, type == Action.Type.UPDATED ? Style.EMPTY : style(type));
		for (Range word : log.changedWords(row, lineSide))
			fill(styles, word, Style.EMPTY.fg(Color.YELLOW).bold());
		if (search != null) {
			Matcher matcher = search.matcher(text).region(0, visible);
			while (matcher.find())
				fill(styles, new Range(matcher.start(), matcher.end()), MATCH);
		}
		int column = -first;
		int start = 0;
		while (start < visible && column < width) {
			int end = start + 1;
			while (end < visible && styles[end].equals(styles[start]))
				end++;
			String part = text.substring(start, end);
			pane.setString(column, y, part, styles[start]);
			column += CharWidth.of(part);
			start = end;
		}
	}

	private static void fill(Style[] styles, Range range, Style style) {
		for (int i = range.start(); i < Math.min(range.end(), styles.length); i++)
			styles[i] = styles[i].patch(style);
	}

	private void renderFold(Buffer buffer, int y, int foldWidth, Range fold) {
		String text = CharWidth.substringByWidth("── " + fold.length() + " unchanged lines ", foldWidth);
		String line = text + "─".repeat(Math.max(0, foldWidth - CharWidth.of(text)));
		buffer.setString(0, y, line, fold.contains(cursor) ? BAR : DISCREET);
	}

	/** Draws a text, cut at the given place when it is too long, over the whole width of the bar. */
	private static void renderBar(Buffer buffer, int x, int y, int barWidth, String text, TruncatePosition cut) {
		if (barWidth < 1)
			return;
		String shown = " " + CharWidth.truncateWithEllipsis(text, barWidth - 1, cut);
		buffer.setString(x, y, shown + " ".repeat(Math.max(0, barWidth - CharWidth.of(shown))), BAR);
	}

	/** The types are not only shown by a color, for the terminals and the people that do not see them. */
	private static String marker(Action.Type type) {
		return switch (type) {
			case ADDED -> "+";
			case DELETED -> "-";
			case UPDATED -> "~";
			case MOVED_UNCHANGED, MOVED_UPDATED -> ">";
			case UNCHANGED, NONE -> " ";
		};
	}

	private static Style style(Action.Type type) {
		return switch (type) {
			case ADDED -> Style.EMPTY.fg(Color.GREEN);
			case DELETED -> Style.EMPTY.fg(Color.RED);
			case UPDATED -> Style.EMPTY.fg(Color.YELLOW);
			case MOVED_UNCHANGED, MOVED_UPDATED -> Style.EMPTY.fg(Color.MAGENTA);
			case UNCHANGED, NONE -> Style.EMPTY;
		};
	}

	private String status() {
		if (input != null)
			return "/" + input + "█";
		List<String> parts = new ArrayList<>();
		if (!message.isEmpty())
			parts.add(message);
		parts.add(position());
		parts.add("+" + log.count(Side.RIGHT, Action.Type.ADDED)
				+ " -" + log.count(Side.LEFT, Action.Type.DELETED)
				+ " ~" + log.count(Side.LEFT, Action.Type.UPDATED)
				+ " >" + log.count(Side.LEFT, Action.Type.MOVED_UNCHANGED, Action.Type.MOVED_UPDATED));
		String matchKeys = search == null ? "" : "  s/S result";
		parts.add(split ? "q quit  c/C change  a/A added  d/D deleted  m move  enter/f unfold  / search" + matchKeys
				: "q quit  c/C change  a/A added  d/D deleted  tab side" + matchKeys);
		return String.join("  |  ", parts);
	}

	private String position() {
		for (int i = 0; i < log.hunks.size(); i++) {
			if (log.hunks.get(i).contains(cursor))
				return "change " + (i + 1) + "/" + log.hunks.size();
		}
		return log.hunks.isEmpty() ? "no changes" : log.hunks.size() + (log.hunks.size() == 1 ? " change" : " changes");
	}
}
