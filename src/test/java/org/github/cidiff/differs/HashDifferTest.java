package org.github.cidiff.differs;

import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;
import org.github.cidiff.TestHelpers;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.github.cidiff.TestHelpers.assertActions;

class HashDifferTest {

	private static void assertDiff(List<Line> left, List<Line> right, List<String> leftActions, List<String> rightActions) {
		Pair<List<Action>> actions = new HashDiffer().diff(left, right, new Options());
		assertActions(actions, Pair.of(leftActions, rightActions));
	}

	@Test
	void unchanged() {
		assertDiff(TestHelpers.makeLog("Foo", "Bar", "Baz"), TestHelpers.makeLog("Foo", "Bar", "Baz"),
				List.of("UNCHANGED:0", "UNCHANGED:1", "UNCHANGED:2"),
				List.of("UNCHANGED:0", "UNCHANGED:1", "UNCHANGED:2"));
	}

	@Test
	void repeatedLines() {
		assertDiff(TestHelpers.makeLog("Foo", "Bar", "Foo"), TestHelpers.makeLog("Foo", "Bar", "Foo", "Foo"),
				List.of("UNCHANGED:0", "UNCHANGED:1", "UNCHANGED:2"),
				List.of("UNCHANGED:0", "UNCHANGED:1", "UNCHANGED:2", "ADDED"));
	}

	@Test
	void updatedAfterAddedLines() {
		// the updated line is further in the right log than the end of the left one
		assertDiff(TestHelpers.makeLog("Foo", "Done in 10 s"), TestHelpers.makeLog("Foo", "New", "Newer", "Done in 12 s"),
				List.of("UNCHANGED:0", "UPDATED:3"),
				List.of("UNCHANGED:0", "ADDED", "ADDED", "UPDATED:1"));
	}

	@Test
	void updatedOnlyOnce() {
		assertDiff(TestHelpers.makeLog("Foo", "Done in 10 s"), TestHelpers.makeLog("Foo", "Done in 12 s", "Done in 14 s"),
				List.of("UNCHANGED:0", "UPDATED:1"),
				List.of("UNCHANGED:0", "UPDATED:1", "ADDED"));
	}

	@Test
	void deleted() {
		assertDiff(TestHelpers.makeLog("Foo", "Gone", "Bar"), TestHelpers.makeLog("Foo", "Bar"),
				List.of("UNCHANGED:0", "DELETED", "UNCHANGED:1"),
				List.of("UNCHANGED:0", "UNCHANGED:2"));
	}
}
