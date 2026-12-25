package org.github.cidiff.clients.tui;

import dev.tamboui.buffer.Buffer;
import dev.tamboui.layout.Rect;
import dev.tamboui.terminal.Frame;
import dev.tamboui.tui.event.KeyCode;
import dev.tamboui.tui.event.KeyEvent;
import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Pair;
import org.github.cidiff.clients.tui.AlignedLog.Range;
import org.github.cidiff.clients.tui.AlignedLog.Row;
import org.github.cidiff.clients.tui.AlignedLog.Side;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.github.cidiff.TestHelpers.makeLog;
import static org.junit.jupiter.api.Assertions.*;

class TuiTest {

	/** Builds a log from the actions of both sides, written like in the tests of the differs. */
	private static AlignedLog align(List<Line> left, List<Line> right, String leftActions, String rightActions) {
		return new AlignedLog(Pair.of(left, right), Pair.of(
				actions(leftActions, left, right, true), actions(rightActions, right, left, false)));
	}

	private static List<Action> actions(String actions, List<Line> lines, List<Line> others, boolean isLeft) {
		String[] all = actions.isEmpty() ? new String[0] : actions.split(" ");
		return IntStream.range(0, all.length).mapToObj(i -> {
			String[] parts = all[i].split(":");
			Line other = parts.length == 1 ? null : others.get(Integer.parseInt(parts[1]));
			Action.Type type = Action.Type.valueOf(parts[0]);
			return isLeft ? new Action(lines.get(i), other, type) : new Action(other, lines.get(i), type);
		}).toList();
	}

	/** Unchanged lines with an added one at the given offset of the right log. */
	private static AlignedLog withAddedLine(int unchanged, int added) {
		List<String> left = IntStream.range(0, unchanged).mapToObj(i -> "line " + i).toList();
		List<String> right = new ArrayList<>(left);
		right.add(added, "the added one");
		String leftActions = String.join(" ", IntStream.range(0, unchanged).mapToObj(i -> "UNCHANGED:" + (i < added ? i : i + 1)).toList());
		String rightActions = String.join(" ", IntStream.rangeClosed(0, unchanged)
				.mapToObj(i -> i == added ? "ADDED" : "UNCHANGED:" + (i < added ? i : i - 1)).toList());
		return align(makeLog(left.toArray(new String[0])), makeLog(right.toArray(new String[0])), leftActions, rightActions);
	}

	private static AlignedLog withMove() {
		return align(makeLog("moved", "a", "b"), makeLog("a", "b", "moved"),
				"MOVED_UNCHANGED:2 UNCHANGED:0 UNCHANGED:1", "UNCHANGED:1 UNCHANGED:2 MOVED_UNCHANGED:0");
	}

	private static DiffScreen screen(AlignedLog log) {
		return new DiffScreen(log, Pair.of("pass.log", "fail.log"));
	}

	private static String render(DiffScreen screen, int width, int height) {
		Buffer buffer = Buffer.empty(new Rect(0, 0, width, height));
		screen.render(Frame.forTesting(buffer));
		StringBuilder text = new StringBuilder();
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++)
				text.append(buffer.get(x, y).symbol());
			text.append('\n');
		}
		return text.toString();
	}

	private static void press(DiffScreen screen, String keys) {
		keys.chars().forEach(c -> screen.handle(c == '\n' ? KeyEvent.ofKey(KeyCode.ENTER) : KeyEvent.ofChar(c)));
	}

	private static void assertShows(String expected, String text) {
		assertTrue(text.contains(expected), () -> "\"" + expected + "\" not in:\n" + text);
	}

	private static void assertHides(String expected, String text) {
		assertFalse(text.contains(expected), () -> "\"" + expected + "\" in:\n" + text);
	}

	@Test
	void alignsMatchingLines() {
		AlignedLog log = withAddedLine(3, 1);
		assertEquals(List.of(new Row(0, 0), new Row(-1, 1), new Row(1, 2), new Row(2, 3)), log.rows);
		assertEquals(List.of(new Range(1, 2)), log.hunks);
		assertEquals(Action.Type.ADDED, log.type(1, Side.RIGHT));
		assertEquals(Action.Type.NONE, log.type(1, Side.LEFT));
	}

	@Test
	void findsOtherSideOfMoves() {
		AlignedLog log = withMove();
		assertEquals(List.of(new Row(0, -1), new Row(1, 0), new Row(2, 1), new Row(-1, 2)), log.rows);
		assertEquals(3, log.matchingRow(0, Side.LEFT));
		assertEquals(0, log.matchingRow(3, Side.RIGHT));
	}

	@Test
	void findsChangedWords() {
		AlignedLog log = align(makeLog("done in 10 s", "a b c"), makeLog("done  in 12 s", "a x y c"),
				"UPDATED:0 UPDATED:1", "UPDATED:0 UPDATED:1");
		assertEquals(List.of(new Range(8, 10)), log.changedWords(0, Side.LEFT));
		assertEquals(List.of(new Range(9, 11)), log.changedWords(0, Side.RIGHT));
		assertEquals(List.of(new Range(2, 3)), log.changedWords(1, Side.LEFT));
		assertEquals(List.of(new Range(2, 3), new Range(4, 5)), log.changedWords(1, Side.RIGHT));
	}

	@Test
	void removesTerminalCommands() {
		assertEquals("error: x", AlignedLog.printable("\u001B[1;31merror\u001B[0m: x\u0008"));
		assertEquals("link", AlignedLog.printable("\u001B]8;;http://x\u001B\\link\u001B]8;;\u0007"));
		assertEquals("a   b", AlignedLog.printable("a\tb"));
		assertEquals("é日😀", AlignedLog.printable("é日😀"));
	}

	@Test
	void foldsLongUnchangedParts() {
		Folds folds = new Folds(21, List.of(new Range(10, 11)));
		// rows 0-6 and 14-20 are folded
		assertEquals(9, folds.size());
		assertEquals(new Range(0, 7), folds.closedAt(5));
		assertEquals(0, folds.itemOf(5));
		assertEquals(4, folds.itemOf(10));
		assertNull(folds.closedAt(7));
		folds.reveal(5);
		assertEquals(15, folds.size());
		assertNull(folds.closedAt(5));
		folds.toggleAll();
		assertEquals(21, folds.size());
		folds.toggleAll();
		assertEquals(9, folds.size());
	}

	@Test
	void showsBothLogsFolded() {
		String text = render(screen(withAddedLine(20, 10)), 120, 20);
		assertShows("pass.log", text);
		assertShows("fail.log", text);
		assertShows("7 unchanged lines", text);
		assertShows("11 + the added one", text);
		assertHides("line 2 ", text);
		assertShows("1 change ", text);
	}

	@Test
	void visitsChangesInBothDirections() {
		DiffScreen screen = screen(withAddedLine(200, 100));
		press(screen, "f");
		assertHides("the added one", render(screen, 120, 12));
		press(screen, "c");
		String text = render(screen, 120, 12);
		assertShows("the added one", text);
		assertShows("change 1/1", text);
		press(screen, "c");
		assertShows("continuing from the start", render(screen, 120, 12));
		press(screen, "GC");
		assertShows("change 1/1", render(screen, 120, 12));
	}

	@Test
	void startsAChangeWhereAKindBegins() {
		AlignedLog log = align(makeLog("a 1", "gone", "gone too", "gone last", "m", "b"), makeLog("a 2", "new", "b", "m"),
				"UPDATED:0 DELETED DELETED DELETED MOVED_UNCHANGED:3 UNCHANGED:2", "UPDATED:0 ADDED UNCHANGED:5 MOVED_UNCHANGED:4");
		// the added line faces a deleted one, and the deleted lines go on after it
		assertEquals(List.of(new Range(0, 1), new Range(1, 4), new Range(4, 5), new Range(6, 7)), log.hunks);
	}

	@Test
	void goesRoundTheChanges() {
		DiffScreen screen = screen(align(makeLog("a 1", "b", "c 1", "d", "e 1"), makeLog("a 2", "b", "c 2", "d", "e 2"),
				"UPDATED:0 UNCHANGED:1 UPDATED:2 UNCHANGED:3 UPDATED:4", "UPDATED:0 UNCHANGED:1 UPDATED:2 UNCHANGED:3 UPDATED:4"));
		press(screen, "C");
		String text = render(screen, 160, 12);
		assertShows("change 3/3", text);
		assertShows("continuing from the end", text);
		press(screen, "c");
		text = render(screen, 160, 12);
		assertShows("change 1/3", text);
		assertShows("continuing from the start", text);
		press(screen, "c");
		text = render(screen, 160, 12);
		assertShows("change 2/3", text);
		assertHides("continuing", text);
		press(screen, "a");
		assertShows("no added line", render(screen, 160, 12));
	}

	@Test
	void visitsOnlyAddedLines() {
		DiffScreen screen = screen(align(makeLog("a 1", "b", "c 1", "gone", "d"), makeLog("a 2", "b", "c 2", "new", "newer", "d"),
				"UPDATED:0 UNCHANGED:1 UPDATED:2 DELETED UNCHANGED:5", "UPDATED:0 UNCHANGED:1 UPDATED:2 ADDED ADDED UNCHANGED:4"));
		press(screen, "a");
		// the added lines are right after an updated line
		assertShows("change 3/3", render(screen, 120, 12));
		press(screen, "a");
		assertShows("change 3/3", render(screen, 120, 12));
		press(screen, "GA");
		assertShows("change 3/3", render(screen, 120, 12));
	}

	@Test
	void visitsOnlyDeletedLines() {
		DiffScreen screen = screen(align(makeLog("a 1", "b", "gone", "c", "lost"), makeLog("a 2", "b", "c"),
				"UPDATED:0 UNCHANGED:1 DELETED UNCHANGED:2 DELETED", "UPDATED:0 UNCHANGED:1 UNCHANGED:3"));
		press(screen, "d");
		assertShows("change 2/3", render(screen, 120, 12));
		press(screen, "d");
		assertShows("change 3/3", render(screen, 120, 12));
		press(screen, "d");
		assertShows("change 2/3", render(screen, 120, 12));
		press(screen, "D");
		assertShows("change 3/3", render(screen, 120, 12));
		press(screen, "D");
		assertShows("change 2/3", render(screen, 120, 12));
		// a narrow terminal shows the log with the deleted lines
		assertShows("pass.log", render(screen, 60, 10));
	}

	@Test
	void visitsSearchResultsInBothDirections() {
		DiffScreen screen = screen(align(makeLog("x 1", "a", "x 2", "x 3"), makeLog("x 1", "a", "x 2", "new", "x 3"),
				"UNCHANGED:0 UNCHANGED:1 UNCHANGED:2 UNCHANGED:4", "UNCHANGED:0 UNCHANGED:1 UNCHANGED:2 ADDED UNCHANGED:3"));
		press(screen, "s");
		assertShows("nothing to search", render(screen, 120, 12));
		press(screen, "/new\n");
		assertShows("change 1/1", render(screen, 120, 12));
		press(screen, "/x\ns");
		assertHides("change 1/1", render(screen, 120, 12));
		press(screen, "C");
		assertShows("change 1/1", render(screen, 120, 12));
	}

	@Test
	void showsAddedLinesWhenNarrow() {
		DiffScreen screen = screen(align(makeLog("a", "gone"), makeLog("a", "new"), "UNCHANGED:0 DELETED", "UNCHANGED:0 ADDED"));
		screen.handle(KeyEvent.ofKey(KeyCode.TAB));
		assertShows("gone", render(screen, 60, 10));
		press(screen, "a");
		assertShows("new", render(screen, 60, 10));
	}

	@Test
	void unfoldsAtCursor() {
		DiffScreen screen = screen(withAddedLine(20, 10));
		press(screen, "\n");
		assertShows("line 2 ", render(screen, 120, 30));
		press(screen, "\n");
		assertHides("line 2 ", render(screen, 120, 30));
	}

	@Test
	void searchesInFolds() {
		DiffScreen screen = screen(withAddedLine(200, 100));
		press(screen, "/LINE 42");
		assertShows("/LINE 42", render(screen, 120, 12));
		press(screen, "\n");
		assertShows("line 42", render(screen, 120, 12));
		press(screen, "/quit\n");
		assertShows("not found", render(screen, 120, 12));
	}

	@Test
	void searchFindsFirstLineOfFold() {
		DiffScreen screen = screen(withAddedLine(20, 10));
		press(screen, "/line 0\n");
		assertShows("line 0 ", render(screen, 120, 30));
		assertHides("not found", render(screen, 120, 30));
	}

	@Test
	void followsMoves() {
		DiffScreen screen = screen(withMove());
		render(screen, 60, 10);
		press(screen, "m");
		assertShows("fail.log", render(screen, 60, 10));
		press(screen, "m");
		assertShows("pass.log", render(screen, 60, 10));
		press(screen, "jm");
		assertShows("not a moved line", render(screen, 120, 10));
	}

	@Test
	void showsOneSideWhenNarrow() {
		DiffScreen screen = screen(withAddedLine(5, 2));
		assertHides("pass.log", render(screen, 60, 10));
		screen.handle(KeyEvent.ofKey(KeyCode.TAB));
		assertShows("pass.log", render(screen, 60, 10));
	}

	@Test
	void scrollsSidewaysToChangedWord() {
		String start = "x".repeat(150);
		DiffScreen screen = screen(align(makeLog("a", start + " old"), makeLog("a", start + " new"),
				"UNCHANGED:0 UPDATED:1", "UNCHANGED:0 UPDATED:1"));
		assertHides("new", render(screen, 120, 10));
		press(screen, "c");
		String text = render(screen, 120, 10);
		assertShows("new", text);
		assertShows("old", text);
		// the other rows do not move
		assertShows("1   a", text);
	}

	@Test
	void acceptsEmptyLogsAndSmallTerminals() {
		String[] wide = new String[]{"日本語😀", "\t\u001B[31mé"};
		for (DiffScreen screen : List.of(
				screen(align(makeLog(), makeLog(), "", "")),
				screen(align(makeLog(), makeLog("a"), "", "ADDED")),
				screen(align(makeLog(wide), makeLog(wide), "UNCHANGED:0 UNCHANGED:1", "UNCHANGED:0 UNCHANGED:1")))) {
			press(screen, "cCaAdDmfsSGg/a\nsSlh \n");
			for (int width = 0; width < 130; width++)
				for (int height = 0; height < 6; height++)
					render(screen, width, height);
			assertFalse(screen.handle(KeyEvent.ofChar('q')));
		}
	}
}
