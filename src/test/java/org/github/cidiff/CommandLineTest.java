package org.github.cidiff;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommandLineTest {

	@Test
	void explainsWrongArguments(@TempDir Path tempDir) throws Exception {
		String log = Files.writeString(tempDir.resolve("a.log"), "a\n").toString();
		String missing = tempDir.resolve("missing.log").toString();
		assertFails("Give two logs to compare: cidiff <left_log_path> <right_log_path>", log);
		assertFails("Give two logs to compare: cidiff <left_log_path> <right_log_path>", log, "-o", "client", "TUI");
		assertFails("Cannot read the log: " + missing, log, missing);
		assertFails("Cannot read the log: " + tempDir, tempDir.toString(), log);
		assertFails("Illegal option: nope", log, log, "-o", "nope", "1");
	}

	/** Runs the command in its own process, because it exits. */
	private static void assertFails(String message, String... args) throws IOException, InterruptedException {
		List<String> command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
				"-cp", System.getProperty("java.class.path"), CiDiff.class.getName()));
		command.addAll(List.of(args));
		Process process = new ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
		String error = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
		assertEquals(message, error.strip());
		assertEquals(1, process.waitFor());
	}
}
