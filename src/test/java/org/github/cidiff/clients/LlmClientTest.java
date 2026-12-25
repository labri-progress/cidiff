package org.github.cidiff.clients;

import org.github.cidiff.Line;
import org.github.cidiff.LogDiffer;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.github.cidiff.TestHelpers.makeLog;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LlmClientTest {

	private static String report(List<String> left, List<String> right, int limit) {
		Pair<List<Line>> lines = Pair.of(makeLog(left.toArray(String[]::new)), makeLog(right.toArray(String[]::new)));
		LlmClient client = new LlmClient(lines, LogDiffer.Algorithm.SEED.construct().diff(lines.left(), lines.right(), new Options()));
		client.files = Pair.of("pass.log", "fail.log");
		return client.report(limit);
	}

	/** The part after the header. */
	private static String body(String report) {
		return report.substring(report.indexOf("\n\n") + 2);
	}

	private static List<String> numbered(String prefix, int count) {
		return IntStream.range(0, count).mapToObj(i -> prefix + "-" + i).toList();
	}

	private static List<String> concat(List<?>... parts) {
		List<String> all = new ArrayList<>();
		for (List<?> part : parts)
			part.forEach(line -> all.add((String) line));
		return all;
	}

	@Test
	void showsChangesWithContext() {
		List<String> steps = numbered("step", 10);
		String report = report(concat(steps, List.of("took 10 s to build", "tests passed")), concat(steps, List.of("took 12 s to build", "BUILD FAILED")), 0);
		assertTrue(report.startsWith("CI log diff: fail.log (failing) compared with pass.log (passing)\n1 added, 1 deleted, 1 updated, 0 moved lines\n"), report);
		assertEquals("""
				... 8 unchanged lines
				  9 step-8
				  10 step-9
				~ 11 took {10 => 12} s to build
				- 12 tests passed
				+ 12 BUILD FAILED
				""", body(report));
		assertEquals("""
				... 7 unchanged lines
				  8 step-7
				  9 step-8
				  10 step-9
				+ 11 error
				""", body(report(steps, concat(steps, List.of("error")), 0)));
	}

	@Test
	void shortensDeletedLines() {
		assertEquals("""
				  1 start
				- 2 test-0
				- 3 test-1
				... 17 deleted lines
				- 21 test-19
				""", body(report(concat(List.of("start"), numbered("test", 20)), List.of("start"), 0)));
	}

	@Test
	void saysWhenNothingChanged() {
		assertEquals("No changes.\n", body(report(List.of("a"), List.of("a"), 0)));
	}

	@Test
	void leavesOutTheLeastUsefulLinesFirst() {
		List<String> left = concat(List.of("took 10 s to build"), numbered("same", 9), numbered("gone", 4), List.of("end"));
		List<String> right = concat(List.of("took 12 s to build"), numbered("same", 9), List.of("end", "alpha", "beta", "gamma", "delta", "epsilon",
				"zeta", "eta", "theta", "iota", "kappa", "lambda", "mu", "BUILD FAILED"));
		String all = report(left, right, 0);
		String[] fromLeastUseful = {"~ 1 took", "- 11 gone-0", "+ 12 alpha", "+ 24 BUILD FAILED"};
		for (String line : fromLeastUseful)
			assertTrue(all.contains(line), all);
		int shortest = Integer.MAX_VALUE;
		for (int limit = all.length(); limit > 500; limit--) {
			String report = report(left, right, limit);
			assertTrue(report.length() <= limit, report.length() + " > " + limit);
			assertEquals(limit < all.length(), report.contains("Shortened"), report);
			for (int i = 1; i < fromLeastUseful.length; i++)
				assertTrue(report.contains(fromLeastUseful[i]) || !report.contains(fromLeastUseful[i - 1]), report);
			shortest = report.length();
		}
		assertTrue(shortest <= 501);
		String report = report(left, right, 501);
		assertTrue(report.contains("+ 24 BUILD FAILED") && !report.contains("+ 12 alpha"), report);
	}

	@Test
	void findsTheFailureAmongNoise() {
		List<String> noise = IntStream.range(0, 500).mapToObj(i -> "Retry " + i + " after error " + (1000 + i)).toList();
		String report = report(List.of("start"), concat(List.of("start"), noise, List.of("compilation failed", "missing symbol foo"), noise), 2000);
		assertTrue(report.contains("compilation failed\n") && report.contains("missing symbol foo\n"), report);
	}

	@Test
	void keepsTheLastStepOfAProgressBar() {
		List<Line> left = makeLog("start");
		// the first three steps are on the same line of the file
		List<Line> right = List.of(new Line(0, 1, "start", "start"), new Line(1, 2, "10%", "at 10%"), new Line(2, 2, "9.5%", "at 9.5%"),
				new Line(3, 2, "100%", "at 100%"), new Line(4, 2, "done", "done"), new Line(5, 3, "7%", "at 7%"));
		Pair<List<Line>> lines = Pair.of(left, right);
		LlmClient client = new LlmClient(lines, LogDiffer.Algorithm.SEED.construct().diff(left, right, new Options()));
		assertEquals("""
				  1 start
				+ 2 at 100%
				+ 2 done
				+ 3 at 7%
				""", body(client.report(0)));
	}

	@Test
	void shortensLongLines() {
		String report = report(List.of("a"), List.of("a", "x".repeat(10_000)), 0);
		assertTrue(report.endsWith("x... (9500 more characters)\n"), report);
	}
}
