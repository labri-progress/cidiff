package org.github.cidiff;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;
import picocli.CommandLine.ParameterException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class GitHubLogsTest {

	private static final String URL = "https://github.com/o/r/actions/runs/";
	private static final String FAILED_RUN = "20\t7\t2026-01-02T00:00:00Z\tfeature\t" + URL + "20";
	private static final String PASSED_RUN = "10\t7\t2026-01-01T00:00:00Z\tfeature\t" + URL + "10";

	@TempDir
	Path directory;

	/** The answers of gh. The key is a part of the command, the first one that matches is used. */
	private final Map<String, String> answers = new LinkedHashMap<>();

	@BeforeEach
	void setup() {
		answers.put("repo view", "o/r\tmain");
		answers.put("status=failure", FAILED_RUN);
		answers.put("branch=feature -f created=<2026-01-02T00:00:00Z", PASSED_RUN);
		answers.put("runs/20/jobs", "200\tsuccess\tlint\n201\tfailure\ttest\n202\ttimed_out\tdeploy");
		answers.put("runs/10/jobs", "100\tsuccess\tlint\n101\tsuccess\ttest\n102\tskipped\tdeploy");
		answers.put("jobs/101/logs", "passing log");
		answers.put("jobs/201/logs", "failing log");
	}

	private boolean oldGh = false;

	private void run(Path output, List<String> args) throws IOException {
		String command = String.join(" ", args);
		if (oldGh && args.contains("--allow-escape-sequences"))
			throw new GitHubLogs.Failure("unknown flag: --allow-escape-sequences");
		String answer = answers.entrySet().stream()
				.filter(entry -> command.contains(entry.getKey()))
				.map(Map.Entry::getValue)
				.findFirst()
				.orElseThrow(() -> new GitHubLogs.Failure("gh: Not Found (HTTP 404) " + command));
		Files.writeString(output, answer);
	}

	private String download(String... args) throws IOException {
		Path pass = directory.resolve("pass.log");
		Path fail = directory.resolve("fail.log");
		new GitHubLogs(this::run).download(request(args), pass, fail);
		return Files.readString(pass) + ", " + Files.readString(fail);
	}

	private static GitHubCommand parse(String... args) {
		CommandLine command = CiDiff.commandLine();
		command.parseArgs(Stream.concat(Stream.of("gh"), Stream.of(args)).toArray(String[]::new));
		return command.getSubcommands().get("gh").getCommand();
	}

	private static GitHubLogs.Request request(String... args) {
		GitHubCommand command = parse(args);
		return GitHubLogs.Request.parse(command.target, command.job);
	}

	private String failure(String... args) {
		return assertThrows(GitHubLogs.Failure.class, () -> download(args)).getMessage();
	}

	@Test
	void comparesTheFailedJobWithTheSameJobInTheLastRunThatPassed() throws IOException {
		assertEquals("passing log, failing log", download());
	}

	@Test
	void worksWithOlderVersionsOfGh() throws IOException {
		oldGh = true;
		assertEquals("passing log, failing log", download());
	}

	@Test
	void usesTheDefaultBranchWhenTheBranchNeverPassed() throws IOException {
		answers.put("branch=feature -f created=<2026-01-02T00:00:00Z", "");
		answers.put("branch=main", PASSED_RUN);
		assertEquals("passing log, failing log", download("o/r"));
	}

	@Test
	void looksAtTheCurrentBranchFirst() throws IOException {
		String other = FAILED_RUN.replace("20\t7", "30\t7");
		answers.remove("status=failure");
		answers.put("branch={branch}", FAILED_RUN);
		answers.put("status=failure", other);
		answers.put("runs/30/jobs", "300\tfailure\ttest");
		answers.put("jobs/300/logs", "other branch");
		assertEquals("passing log, failing log", download());
		assertEquals("passing log, other branch", download("o/r"));
		// no failure on the current branch
		answers.put("branch={branch}", "");
		assertEquals("passing log, other branch", download());
	}

	@Test
	void usesTheRunAndTheJobOfTheUrl() throws IOException {
		answers.remove("status=failure");
		answers.put("runs/21/attempts/1/jobs", "301\tfailure\ttest");
		answers.put("runs/21/jobs", "200\tfailure\tlint\n301\tfailure\ttest");
		answers.put("runs/21", FAILED_RUN.replace("20\t7", "21\t7"));
		answers.put("jobs/301/logs", "log of the url");
		assertEquals("passing log, log of the url", download(URL + "21/job/301?pr=3"));
		assertEquals("passing log, log of the url", download(URL + "21/attempts/1"));
	}

	@Test
	void usesTheNameOfTheJob() throws IOException {
		assertEquals("passing log, failing log", download("--job", "test"));
		assertTrue(failure("--job", "lint").contains("Failed jobs:\n  test\n  deploy"));
	}

	@Test
	void explainsWhyThereIsNothingToCompare() {
		assertTrue(failure("--job", "deploy").startsWith("The job \"deploy\" did not run"));
		answers.remove("jobs/101/logs");
		assertTrue(failure().contains("GitHub deletes the logs"));
		answers.put("branch=", "");
		answers.put("branch=feature -f created=<2026-01-02T00:00:00Z", "");
		assertTrue(failure().startsWith("No run of this workflow passed before"));
		answers.put("runs/20/jobs", "200\tsuccess\tlint");
		assertTrue(failure().startsWith("No failed job"));
		answers.put("status=failure", "");
		assertTrue(failure().startsWith("No failed run"));
	}

	@Test
	void parsesTheArguments() {
		assertThrows(GitHubLogs.Failure.class, () -> request("pass.log"));
		assertThrows(ParameterException.class, () -> parse("--job"));
		assertThrows(ParameterException.class, () -> parse("--keep"));
		assertThrows(ParameterException.class, () -> parse("--keep", "--client", "html"));
		assertEquals("20", request(URL + "20/job/201").run());
		assertEquals("201", request(URL + "20/job/201").jobId());
		assertNull(request(URL + "20/job/201", "--job", "test").jobId());
		for (String[] args : new String[][]{{"o/r", "--job", "test", "--keep", "logs", "--client", "llm"}, {"-c", "LLM", "-k", "logs", "-j", "test", "o/r"}}) {
			GitHubCommand command = parse(args);
			assertEquals("o/r", command.target);
			assertEquals("test", command.job);
			assertEquals(Path.of("logs"), command.keep);
			assertEquals(DiffClient.Type.LLM, command.options.clientType());
			assertEquals(LogParser.Type.GITHUB, command.options.parser());
		}
		assertNull(parse().keep);
		assertEquals(LogParser.Type.DRAIN, parse("-p", "drain").options.parser());
	}

}
