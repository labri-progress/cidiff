package org.github.cidiff;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlReportTest {

	private static String report(Path directory, String left, String right) throws IOException {
		Path report = directory.resolve("report.html");
		CiDiff.main(new String[]{Files.writeString(directory.resolve("old.log"), left).toString(),
				Files.writeString(directory.resolve("new.log"), right).toString(), "-c", "html", "-o", report.toString()});
		return Files.readString(report);
	}

	@Test
	void loadsNothing(@TempDir Path tempDir) throws IOException {
		String html = report(tempDir, "a\n", "a\nb\n");
		assertTrue(html.contains("base64,d09GMg"), "the woff2 font should be embedded");
		assertTrue(html.contains("<link rel=\"icon\" type=\"image/svg+xml\" href=\"data:"), "the icon should be embedded");
		assertFalse(Pattern.compile("(src|href)=\"(?!#|data:)|@import|url\\(\"?(?!\"?data:)").matcher(html).find());
	}

	@Test
	void hasTheLinesInHtml(@TempDir Path tempDir) throws IOException {
		String same = "same\n".repeat(20);
		String html = report(tempDir, same + "took 10 s to build\nend\n", same + "took 12 s to build\n\n<script>alert(1)</script> &amp;\nend\n");
		assertTrue(html.contains("<details><summary>17 unchanged lines</summary>"), html);
		assertTrue(html.contains("<i>21</i><pre class=\"updated\">took <mark>10</mark> s to build</pre><i>21</i><pre class=\"updated\">took <mark>12</mark> s to build</pre>"));
		assertTrue(html.contains("<i></i><pre class=\"none\"></pre><i>23</i><pre class=\"added\">&lt;script&gt;alert(1)&lt;/script&gt; &amp;amp;</pre>"));
		assertFalse(html.contains("<script>alert"));
	}

	@Test
	void shortensVeryLongLines(@TempDir Path tempDir) throws IOException {
		String html = report(tempDir, "a\n", "a\n" + "x".repeat(5_010) + "\n");
		assertTrue(html.contains("x".repeat(5_000) + "<em> ... 10 more characters</em></pre>"));
	}

	@Test
	void linksTheSidesOfAMovedLine(@TempDir Path tempDir) throws IOException {
		String html = report(tempDir, "a unique moved line\none\ntwo\nthree\n", "one\ntwo\nthree\na unique moved line\n");
		Matcher link = Pattern.compile("<div class=\"r[ cad]*\" id=\"(r\\d+)\"><i><a href=\"#(r\\d+)\"").matcher(html);
		assertTrue(link.find(), html);
		assertTrue(html.contains("id=\"" + link.group(2) + "\""));
	}
}
