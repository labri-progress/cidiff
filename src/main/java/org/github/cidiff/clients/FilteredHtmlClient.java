package org.github.cidiff.clients;

import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;

import java.util.List;
import java.util.Map;

public class FilteredHtmlClient extends AbstractDiffClient {

	public FilteredHtmlClient(Pair<List<Line>> lines, Pair<List<Action>> actions) {
		super(lines, actions);
	}
	
	@Override
	public void execute(Options options) {
		HtmlClient.writeReport("filtered.mustache", options, Map.of(
				"left-lines", HtmlClient.scriptLines(this.lines.left()),
				"right-lines", HtmlClient.scriptLines(this.lines.right()),
				"right-numbers", HtmlClient.lineNumbers(this.lines.right()),
				"right-actions", this.actions.right().stream().map(A::from).toList()
		));
	}

	private record A(String type, int left, int right) {
		private static A from(Action action) {
			return switch(action.type()) {
				case ADDED -> new A(action.type().toString().toLowerCase(), -1, action.right().index());
				case DELETED -> new A(action.type().toString().toLowerCase(), action.left().index(), -1);
				default -> new A(action.type().toString().toLowerCase(), action.left().index(), action.right().index());
			};
		}
	}

}
