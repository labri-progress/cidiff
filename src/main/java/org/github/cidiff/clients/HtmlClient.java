package org.github.cidiff.clients;

import com.github.mustachejava.DefaultMustacheFactory;
import com.github.mustachejava.reflect.MapObjectHandler;
import org.apache.commons.text.StringEscapeUtils;
import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;
import org.github.cidiff.Utils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HtmlClient extends AbstractDiffClient {

	public HtmlClient(Pair<List<Line>> lines, Pair<List<Action>> actions) {
		super(lines, actions);
	}

	@Override
	public void execute(Options options) {
		Pair.Free<Pair<List<Line>>, Pair<List<Action>>> aligned = Utils.alignLines(this.lines, this.actions);
		this.lines = aligned.left();
		this.actions = aligned.right();
		writeReport("monaco.mustache", options, Map.of(
				"left-lines", scriptLines(this.lines.left()),
				"right-lines", scriptLines(this.lines.right()),
				"left-actions", this.actions.left().stream().map(a -> actionData(a, true)).toList(),
				"right-actions", this.actions.right().stream().map(a -> actionData(a, false)).toList()
		));
	}

	static void writeReport(String template, Options options, Map<String, ?> data) {
		DefaultMustacheFactory factory = new DefaultMustacheFactory();
		factory.setObjectHandler(new MapObjectHandler());
		var mustache = factory.compile(template);
		try (var writer = Files.newBufferedWriter(Path.of(options.htmlOutput()))) {
			mustache.execute(writer, data);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static List<String> scriptLines(List<Line> lines) {
		// Hide '<' from the HTML parser while preserving the original text in JavaScript.
		return lines.stream().map(Line::value).map(StringEscapeUtils::escapeJson)
				.map(line -> line.replace("<", "\\u003c")).toList();
	}

	private static Map<String, Object> actionData(Action action, boolean isLeft) {
		Line other = isLeft ? action.right() : action.left();
		return Map.of("type", action.type().name().toLowerCase(Locale.ROOT), "line", other.index());
	}
}
