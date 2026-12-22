package org.github.cidiff;

import org.github.cidiff.clients.JsonClient;
import org.github.cidiff.clients.JsonReportClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ResourceLock(Resources.SYSTEM_OUT)
class JsonReportTest {

	@TempDir Path tempDir;

	@Test
	void reportsPhysicalLinesAfterSkippingBlanks() throws Exception {
		Path oldLog = Files.writeString(tempDir.resolve("old.log"), "anchor\n\nold message\nend\n");
		Path newLog = Files.writeString(tempDir.resolve("new.log"),
				"anchor\n2021-10-19T13:45:43.6326799Z \n\nnew message\nend\n");

		String output = capture(() -> CiDiff.main(new String[]{oldLog.toString(), newLog.toString(),
				"-o", "parser", "GITHUB", "-o", "differ", "LCS", "-o", "client", "JSON_V1"}));

		assertEquals("""
				{"schema_version":1,"changes":[{"type":"DELETED","old_line":3,"new_line":null},{"type":"ADDED","old_line":null,"new_line":4}]}""", output);
	}

	@Test
	void reportsCarriageReturnFragmentsOnTheirPhysicalLine() throws Exception {
		Path oldLog = Files.writeString(tempDir.resolve("old.log"), "anchor\r\nstep 1\rstep 2\r\n\nend");
		Path newLog = Files.writeString(tempDir.resolve("new.log"), "anchor\r\nstep 1\rstep 2\r\n\nnew one\rnew two\nend");

		String output = capture(() -> CiDiff.main(new String[]{oldLog.toString(), newLog.toString(),
				"-o", "differ", "LCS", "-o", "client", "JSON_V1"}));

		assertEquals("""
				{"schema_version":1,"changes":[{"type":"ADDED","old_line":null,"new_line":4}]}""", output);
	}

	@Test
	void emitsEachMoveAndUpdateOnceInOrder() {
		Line oldLine = new Line(0, 2, "old", "old");
		Line newLine = new Line(1, 7, "new", "new");
		Action moved = Action.movedUpdated(oldLine, newLine, 0.9);
		Action updated = Action.updated(new Line(1, 4, "before", "before"),
				new Line(0, 5, "after", "after"), 0.6);
		Action unchanged = Action.unchanged(new Line(2, "same"), new Line(2, "same"), 1);
		Pair<List<Action>> actions = Pair.of(List.of(updated, unchanged, moved), List.of(moved, updated, unchanged));
		JsonReportClient client = new JsonReportClient(Pair.of(List.of(), List.of()), actions);

		assertEquals("""
				{"schema_version":1,"changes":[{"type":"MOVED_UPDATED","old_line":2,"new_line":7},{"type":"UPDATED","old_line":4,"new_line":5}]}""",
				capture(() -> client.execute(new Options())));
	}

	@Test
	void legacyJsonHasNoTrailingComma() {
		Action deleted = Action.deleted(new Line(0, "old"));
		Action added = Action.added(new Line(1, "new"));
		JsonClient client = new JsonClient(Pair.of(List.of(), List.of()), Pair.of(List.of(deleted), List.of(added)));

		assertEquals("[\n\t{\"type\":\"DELETED\",\"left\":0},\n\t{\"type\":\"ADDED\",\"right\":1}]",
				capture(() -> client.execute(new Options())));
	}

	private static String capture(Runnable run) {
		PrintStream original = System.out;
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		try (PrintStream stream = new PrintStream(output, true, StandardCharsets.UTF_8)) {
			System.setOut(stream);
			run.run();
		} finally {
			System.setOut(original);
		}
		return output.toString(StandardCharsets.UTF_8).stripTrailing();
	}
}
