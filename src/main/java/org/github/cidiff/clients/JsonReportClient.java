package org.github.cidiff.clients;

import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class JsonReportClient extends AbstractDiffClient {

	public JsonReportClient(Pair<List<Line>> lines, Pair<List<Action>> actions) {
		super(lines, actions);
	}

	@Override
	public void execute(Options options) {
		String report = Stream.concat(actions.left().stream(), actions.right().stream())
				.filter(action -> !action.type().isIn(Action.Type.NONE, Action.Type.UNCHANGED))
				.map(Change::from)
				.distinct()
				.sorted(Comparator.comparingInt(Change::position)
						.thenComparing(Change::oldLine, Comparator.nullsLast(Comparator.naturalOrder()))
						.thenComparing(Change::newLine, Comparator.nullsLast(Comparator.naturalOrder()))
						.thenComparing(change -> change.type().name()))
				.map(Change::toJson)
				.collect(Collectors.joining(",", "{\"schema_version\":1,\"changes\":[", "]}"));
		System.out.println(report);
	}

	private record Change(Action.Type type, Integer oldLine, Integer newLine) {
		private static Change from(Action action) {
			return new Change(action.type(), lineNumber(action.left()), lineNumber(action.right()));
		}

		private static Integer lineNumber(Line line) {
			return line == null ? null : line.lineNumber();
		}

		private int position() {
			return oldLine == null ? newLine : oldLine;
		}

		private String toJson() {
			return "{\"type\":\"" + type.name() + "\",\"old_line\":" + oldLine + ",\"new_line\":" + newLine + "}";
		}
	}
}
