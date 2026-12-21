package org.github.cidiff;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlReportTest {

	@ParameterizedTest
	@EnumSource(value = DiffClient.Type.class, names = {"HTML", "FILTERED_HTML"})
	void rendersActionsAndEscapesLogTextForInlineScripts(DiffClient.Type client, @TempDir Path tempDir) throws IOException {
		String line = "text\t\"quoted\" \\ <!-- <script> </script> 世界";
		Path oldLog = Files.writeString(tempDir.resolve("old.log"), "anchor\n");
		Path newLog = Files.writeString(tempDir.resolve("new.log"), "anchor\n" + line + "\n");
		Path report = tempDir.resolve("report.html");

		CiDiff.main(new String[]{oldLog.toString(), newLog.toString(), "-o", "differ", "LCS",
				"-o", "client", client.name(), "-o", "client.html.output", report.toString()});

		String html = Files.readString(report);
		assertTrue(html.contains("import * as monaco from \"monaco-editor\";"));
		assertTrue(html.contains("editor/editor.worker?"));
		assertFalse(html.contains("min/vs/loader.js"));
		String added = client == DiffClient.Type.HTML ? "{type:\"added\",line:1}" : "{type: \"added\", left:-1, right:1}";
		assertTrue(html.contains(added));
		assertTrue(html.contains("text\\t\\\"quoted\\\" \\\\ \\u003c!-- \\u003cscript> \\u003c\\/script> \\u4E16\\u754C"));
		assertFalse(html.contains(line));
	}
}
