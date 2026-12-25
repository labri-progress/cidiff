package org.github.cidiff.clients;

import com.github.mustachejava.DefaultMustacheFactory;
import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;
import org.github.cidiff.clients.tui.AlignedLog;
import org.github.cidiff.clients.tui.AlignedLog.Range;
import org.github.cidiff.clients.tui.AlignedLog.Side;
import org.github.cidiff.clients.tui.Folds;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Writes a web page that loads nothing from the internet. The lines, the colors and the folds are plain HTML, so they
 * also work where scripts are blocked. The script of the page only adds the shortcuts, the search and the overview.
 */
public final class HtmlClient extends AbstractDiffClient {

	/** The browser does not draw the blocks of rows that are out of the screen. */
	private static final int BLOCK_SIZE = 50;
	/** Some logs have lines of 200,000 characters, which would fill many screens. */
	private static final int MAX_LINE_LENGTH = 5_000;

	public HtmlClient(Pair<List<Line>> lines, Pair<List<Action>> actions) {
		super(lines, actions);
	}

	@Override
	public void execute(Options options) {
		AlignedLog log = new AlignedLog(lines, actions);
		Map<String, Object> data = new HashMap<>();
		putName(data, "left", files == null ? "left log" : files.left());
		putName(data, "right", files == null ? "right log" : files.right());
		data.put("added", log.count(Side.RIGHT, Action.Type.ADDED));
		data.put("deleted", log.count(Side.LEFT, Action.Type.DELETED));
		data.put("updated", log.count(Side.LEFT, Action.Type.UPDATED));
		data.put("moved", log.count(Side.LEFT, Action.Type.MOVED_UNCHANGED, Action.Type.MOVED_UPDATED));
		data.put("rows", rows(log));
		// embedded, so that it is available offline and on machines where it is not installed
		try (InputStream font = HtmlClient.class.getResourceAsStream("/JetBrainsMono-Regular.woff2");
				Writer writer = Files.newBufferedWriter(Path.of(options.htmlOutput()))) {
			data.put("font", Base64.getEncoder().encodeToString(font.readAllBytes()));
			new DefaultMustacheFactory().compile("report.mustache").execute(writer, data);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Separates the directory, which is less visible in the page. */
	private static void putName(Map<String, Object> data, String side, String file) {
		int name = Math.max(file.lastIndexOf('/'), file.lastIndexOf('\\')) + 1;
		data.put(side + "-directory", file.substring(0, name));
		data.put(side + "-name", file.substring(name));
	}

	private static String rows(AlignedLog log) {
		Set<Integer> changes = starts(log.hunks);
		Set<Integer> additions = starts(log.additions);
		Set<Integer> deletions = starts(log.deletions);
		Folds folds = new Folds(log.rows.size(), log.hunks);
		StringBuilder html = new StringBuilder();
		int inBlock = 0;
		for (int item = 0; item < folds.size(); item++) {
			int row = folds.rowAt(item);
			Range fold = folds.closedAt(row);
			if (inBlock > 0 && (fold != null || inBlock == BLOCK_SIZE)) {
				html.append("</section>\n");
				inBlock = 0;
			}
			if (fold != null) {
				html.append("<details><summary>").append(fold.end() - fold.start()).append(" unchanged lines</summary>\n");
				for (int start = fold.start(); start < fold.end(); start += BLOCK_SIZE) {
					html.append("<section>\n");
					for (int i = start; i < Math.min(fold.end(), start + BLOCK_SIZE); i++)
						row(html, log, i, "");
					html.append("</section>\n");
				}
				html.append("</details>\n");
			} else {
				if (inBlock++ == 0)
					html.append("<section>\n");
				// where the shortcuts stop
				row(html, log, row, (changes.contains(row) ? " c" : "") + (additions.contains(row) ? " a" : "") + (deletions.contains(row) ? " d" : ""));
			}
		}
		if (inBlock > 0)
			html.append("</section>\n");
		return html.toString();
	}

	private static Set<Integer> starts(List<Range> ranges) {
		Set<Integer> starts = new HashSet<>();
		ranges.forEach(range -> starts.add(range.start()));
		return starts;
	}

	private static void row(StringBuilder html, AlignedLog log, int row, String stops) {
		boolean isMoved = isMoved(log.type(row, Side.LEFT)) || isMoved(log.type(row, Side.RIGHT));
		html.append("<div class=\"r").append(stops).append('"');
		// the target of the link on the other side of a moved line
		if (isMoved)
			html.append(" id=\"r").append(row).append('"');
		html.append('>');
		cell(html, log, row, Side.LEFT);
		cell(html, log, row, Side.RIGHT);
		html.append("</div>\n");
	}

	private static void cell(StringBuilder html, AlignedLog log, int row, Side side) {
		if (!log.hasLine(row, side)) {
			html.append("<i></i><pre class=\"none\"></pre>");
			return;
		}
		Action.Type type = log.type(row, side);
		html.append("<i>");
		if (isMoved(type))
			html.append("<a href=\"#r").append(log.matchingRow(row, side)).append("\" title=\"Go to the other side of this moved line\">")
					.append(log.lineNumber(row, side)).append("</a>");
		else
			html.append(log.lineNumber(row, side));
		html.append("</i><pre");
		if (type != Action.Type.UNCHANGED)
			html.append(" class=\"").append(isMoved(type) ? "moved" : type.name().toLowerCase()).append('"');
		html.append('>');
		String text = log.text(row, side);
		int length = Math.min(text.length(), MAX_LINE_LENGTH);
		int end = 0;
		for (Range word : log.changedWords(row, side)) {
			if (word.start() >= length)
				break;
			escape(html, text, end, word.start());
			end = Math.min(word.end(), length);
			html.append("<mark>");
			escape(html, text, word.start(), end);
			html.append("</mark>");
		}
		escape(html, text, end, length);
		if (length < text.length())
			html.append("<em> ... ").append(text.length() - length).append(" more characters</em>");
		html.append("</pre>");
	}

	private static boolean isMoved(Action.Type type) {
		return type.isIn(Action.Type.MOVED_UNCHANGED, Action.Type.MOVED_UPDATED);
	}

	private static void escape(StringBuilder html, String text, int start, int end) {
		for (int i = start; i < end; i++) {
			char c = text.charAt(i);
			switch (c) {
				case '<' -> html.append("&lt;");
				case '>' -> html.append("&gt;");
				case '&' -> html.append("&amp;");
				default -> html.append(c);
			}
		}
	}
}
