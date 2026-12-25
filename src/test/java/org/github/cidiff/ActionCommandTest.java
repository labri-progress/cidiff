package org.github.cidiff;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ActionCommandTest {

	private static final String URL = "https://github.com/o/r/actions/runs/";
	private static final String SAME = IntStream.range(0, 30).mapToObj(i -> "step number " + i + "\n").collect(Collectors.joining());

	@TempDir
	Path directory;

	/** The answers of gh. The key is a part of the command, the first one that matches is used. */
	private final Map<String, String> answers = new LinkedHashMap<>();
	private final ActionCommand command = new ActionCommand();

	@BeforeEach
	void setup() {
		answers.put("repo view", "o/r\tmain");
		answers.put("status=success", "10\t7\t2026-01-01T00:00:00Z\tmain\t" + URL + "10");
		answers.put("runs/20/jobs", "200\tsuccess\tlint\n201\tfailure\ttest\n202\t\tcidiff");
		answers.put("runs/10/jobs", "100\tsuccess\tlint\n101\tsuccess\ttest");
		answers.put("runs/20", "20\t7\t2026-01-02T00:00:00Z\tmain\t" + URL + "20");
		answers.put("jobs/101/logs", SAME + "commit aaa\nMyTest > adds() PASSED\n" + SAME);
		answers.put("jobs/201/logs", "a new line\n" + SAME + "commit bbb\nMyTest > adds() FAILED\n    expected: <1> but was: <2>\n" + SAME);
		command.url = URL + "20";
		command.directory = directory;
		command.retryDelay = 0;
		command.logs = new GitHubLogs((output, args) -> {
			String line = String.join(" ", args);
			Files.writeString(output, answers.entrySet().stream().filter(entry -> line.contains(entry.getKey())).map(Map.Entry::getValue)
					.findFirst().orElseThrow(() -> new GitHubLogs.Failure("gh: Not Found (HTTP 404)")));
		});
	}

	private String summary() throws IOException {
		assertEquals(0, command.call());
		return Files.readString(directory.resolve("summary.md"));
	}

	@Test
	void showsTheLinesOfTheFailure() throws IOException {
		assertEquals("""
				## Why <code>test</code> failed

				These lines are not in [the last run that passed](https://github.com/o/r/actions/runs/10):

				```text
				33 MyTest > adds() FAILED
				34     expected: <1> but was: <2>
				```

				**[Open the full comparison](CIDIFF_REPORT_1)**

				""", summary());
		assertTrue(Files.readString(directory.resolve("report-1/cidiff-test.html")).contains("run 10/"));
	}

	@Test
	void comparesEveryFailedJob() throws IOException {
		command.attempt = 2;
		answers.put("runs/20/jobs", IntStream.range(1, 8).mapToObj(i -> "201\tfailure\ttest").collect(Collectors.joining("\n")));
		String summary = summary();
		assertTrue(summary.contains("(CIDIFF_REPORT_5)"));
		assertTrue(summary.endsWith("These ones failed too: <code>test</code>, <code>test</code>\n"), summary);
		assertTrue(Files.exists(directory.resolve("report-1/cidiff-test-attempt-2.html")));
		assertTrue(Files.exists(directory.resolve("report-5/cidiff-test-attempt-2-5.html")));
	}

	@Test
	void explainsWhyThereIsNoComparison() throws IOException {
		command.job = "lint";
		assertEquals("CiDiff found no failed job to compare with the name <code>lint</code>.\n", summary());
		command.job = "";
		answers.put("status=success", "");
		assertTrue(summary().startsWith("## <code>test</code> failed\n\nCiDiff could not compare its log. No run of this workflow passed before"));
		answers.remove("runs/20/jobs");
		answers.remove("runs/20");
		assertTrue(summary().startsWith("CiDiff could not read the jobs of this run"));
	}

	@Test
	void doesNotLetTheLogOrTheNamesChangeThePage() throws IOException {
		answers.put("runs/20/jobs", "201\tfailure\ta <b> [x](y) `z`");
		answers.put("runs/10/jobs", "101\tsuccess\ta <b> [x](y) `z`");
		answers.put("jobs/201/logs", SAME + "error ```\n## title\n" + SAME);
		String summary = summary();
		assertTrue(summary.startsWith("## Why <code>a &#60;b&#62; &#91;x&#93;&#40;y&#41; &#96;z&#96;</code> failed"), summary);
		assertTrue(summary.contains("\n````text\n"), summary);
		assertTrue(Files.exists(directory.resolve("report-1/cidiff-a-b-x-y-z.html")));
	}
}
