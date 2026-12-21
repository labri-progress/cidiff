package org.github.cidiff.clients;

import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;

import java.util.List;
import java.util.Locale;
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
				"right-actions", this.actions.right().stream().map(FilteredHtmlClient::actionData).toList()
		));
	}

	private static Map<String, Object> actionData(Action action) {
		return Map.of(
				"type", action.type().name().toLowerCase(Locale.ROOT),
				"left", action.left() == null ? -1 : action.left().index(),
				"right", action.right() == null ? -1 : action.right().index()
		);
	}
}
