package org.github.cidiff.clients;

import com.github.mustachejava.DefaultMustacheFactory;
import com.github.mustachejava.Mustache;
import org.apache.commons.text.StringEscapeUtils;
import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;
import org.github.cidiff.Utils;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
				"left-numbers", lineNumbers(this.lines.left()),
				"right-numbers", lineNumbers(this.lines.right()),
				"left-actions", this.actions.left().stream().map(a -> A.from(a, true)).toList(),
				"right-actions", this.actions.right().stream().map(a -> A.from(a, false)).toList()
		));
	}

	/**
	 * Render a template to the output file set in the options.
	 * The font is embedded in the report so it is available offline and on machines where it is not installed.
	 */
	static void writeReport(String template, Options options, Map<String, Object> data) {
		Mustache mustache = new DefaultMustacheFactory().compile(template);
		try (InputStream font = HtmlClient.class.getResourceAsStream("/JetBrainsMono-Regular.woff2");
				Writer writer = Files.newBufferedWriter(Path.of(options.htmlOutput()))) {
			Map<String, Object> scope = new HashMap<>(data);
			scope.put("font", Base64.getEncoder().encodeToString(font.readAllBytes()));
			mustache.execute(writer, scope);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Escape the value of the lines so they can be written in a JavaScript string inside a script element.
	 */
	static List<String> scriptLines(List<Line> lines) {
		// '<' is hidden from the HTML parser, otherwise a log containing "<!-- <script>" breaks the page
		return lines.stream().map(Line::value).map(StringEscapeUtils::escapeJson)
				.map(line -> line.replace("<", "\\u003c")).toList();
	}

	/**
	 * List the line numbers in the original file, separated by commas. Padding lines have the number 0.
	 */
	static String lineNumbers(List<Line> lines) {
		return lines.stream().map(line -> String.valueOf(line.lineNumber())).collect(Collectors.joining(","));
	}

	private record A(String type, int line) {
		private static A from(Action action, boolean isLeft) {
			return new A(action.type().toString().toLowerCase(), isLeft ? action.right().index() : action.left().index());
		}
	}


}
