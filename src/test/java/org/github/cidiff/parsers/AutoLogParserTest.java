package org.github.cidiff.parsers;

import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class AutoLogParserTest {

	@TempDir
	Path directory;

	private List<Line> parse(String log) throws IOException {
		return new AutoLogParser().parse(Files.writeString(directory.resolve("job.log"), log).toString(), new Options());
	}

	private List<String> values(String log) throws IOException {
		return parse(log).stream().map(Line::value).toList();
	}

	@Test
	void readsGitHubLogs() throws IOException {
		assertEquals(List.of("Set up job", "  indented", "no timestamp"), values("""
				\uFEFF2021-10-19T13:45:43.6326799Z Set up job
				2021-10-19T13:45:43.6326799Z   indented
				2021-10-19T13:45:43.6326799Z\s
				no timestamp
				"""));
	}

	@Test
	void readsTheLogsOfGhRunView() throws IOException {
		assertEquals(List.of("Runner version", "##[group]Run a\tb", "a\tb\tc"), values("""
				build (17)\tSet up job\t\uFEFF2021-12-01T13:00:40.1077661Z Runner version
				build (17)\tUNKNOWN STEP\t2021-12-01T13:00:41.1077661Z ##[group]Run a\tb
				a\tb\tc
				"""));
	}

	@Test
	void readsGitLabLogs() throws IOException {
		List<Line> lines = parse("""
				2026-12-24T08:17:44.918977Z 00O \u001B[0KRunning with gitlab-runner 19.8.0\u001B[0;m
				2026-12-24T08:17:44.919318Z 00O section_start:1798100264:prepare_executor\r\u001B[0K
				2026-12-24T08:17:44.919322Z 00O+\u001B[0K\u001B[36;1mPreparing the executor\u001B[0;m\u001B[0;m
				2026-12-24T08:17:45.012776Z 01E   warning
				""");
		assertEquals(List.of("Running with gitlab-runner 19.8.0", "section_start:1798100264:prepare_executor", "Preparing the executor", "  warning"),
				lines.stream().map(Line::value).toList());
		assertEquals(List.of(1, 2, 3, 4), lines.stream().map(Line::lineNumber).toList());
	}

	@Test
	void readsJenkinsLogs() throws IOException {
		assertEquals(List.of("Started by timer", "[Pipeline] Start of Pipeline", "[INFO] done"), values("""
				Started by timer
				[2022-06-14T17:02:52.739Z] [Pipeline] Start of Pipeline
				[2022-06-14T17:02:53.001Z] [\u001B[1;34mINFO\u001B[m] done
				"""));
	}

	@Test
	void keepsTheOtherDates() throws IOException {
		List<String> lines = List.of("2022-06-14T17:02:52Z a", "2022-06-14 17:02:52.739 b", "built at 2021-10-19T13:45:43.6326799Z", "2022-06-14T17:02:52.739123Z c");
		assertEquals(lines, values(String.join("\n", lines)));
	}

	/** The annotations are indexes of lines read by the GitHub parser, which misses some of the terminal codes. */
	@Test
	void readsTheAnnotatedLogsLikeTheGitHubParser() throws IOException {
		try (Stream<Path> files = Files.walk(Path.of("data", "annotated"))) {
			List<String> logs = files.map(Path::toString).filter(file -> file.endsWith("failure.log")).toList();
			assertEquals(100, logs.size());
			for (String log : logs)
				assertEquals(content(new GithubLogParser().parse(log, new Options())), content(new AutoLogParser().parse(log, new Options())), log);
		}
	}

	private static List<String> content(List<Line> lines) {
		return lines.stream()
				.map(line -> line.index() + " " + line.lineNumber() + " " + AutoLogParser.TERMINAL_CODE.matcher(line.value()).replaceAll(""))
				.toList();
	}
}
