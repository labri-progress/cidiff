package org.github.cidiff;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandLineTest {

	@Test
	void explainsWrongArguments(@TempDir Path tempDir) throws Exception {
		String log = Files.writeString(tempDir.resolve("a.log"), "a\n").toString();
		String missing = tempDir.resolve("missing.log").toString();
		String help = "\nRun cidiff --help to list the options.";
		assertFails("Give two logs to compare: cidiff PASSING_LOG FAILING_LOG" + help, log);
		assertFails("Give two logs to compare: cidiff PASSING_LOG FAILING_LOG" + help, log, "--client", "tui");
		assertFails("Cannot read the log: " + missing, log, missing);
		assertFails("Cannot read the log: " + tempDir, tempDir.toString(), log);
		assertFails("--output only works with --client html" + help, log, log, "--output", "report.html", "-c", "tui");
		assertFails("--show only works with --client console" + help, log, log, "--show", "deleted", "--output", "report.html");
		assertFails("--trim only works with --parser trimming" + help, log, log, "--trim", "3", "-p", "github");
		assertFails("Write gh first, then its options: cidiff gh [OWNER/REPO | RUN_URL] [OPTIONS]\nRun cidiff gh --help to list the options.",
				"--client", "html", "gh");
	}

	@Test
	void helpListsAllValues() {
		String help = CiDiff.commandLine().getUsageMessage();
		for (Enum<?>[] values : new Enum<?>[][]{DiffClient.Type.values(), LogDiffer.Algorithm.values(), LogParser.Type.values(), Metric.values()}) {
			for (Enum<?> value : values)
				assertTrue(help.contains(value.name()), value.name());
		}
		for (String title : List.of("Input:", "Output:", "Algorithm:", "Commands:"))
			assertTrue(help.contains(title), title);
	}

	@Test
	void showsTheVersion() {
		StringWriter out = new StringWriter();
		int code = CiDiff.commandLine().setOut(new PrintWriter(out)).execute("--version");
		assertEquals(0, code);
		assertEquals("cidiff dev", out.toString().strip());
	}

	/** Runs the command in its own process, because it exits. */
	private static void assertFails(String message, String... args) throws IOException, InterruptedException {
		List<String> command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
				"-cp", System.getProperty("java.class.path"), CiDiff.class.getName()));
		command.addAll(List.of(args));
		Process process = new ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
		String error = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
		assertEquals(message, error.strip().replace(System.lineSeparator(), "\n"));
		assertEquals(1, process.waitFor());
	}
}
