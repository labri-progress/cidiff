package org.github.cidiff.clients;

import org.github.cidiff.CiDiff;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleClientTest {

	@Test
	void showsTheLineNumbersOfTheOriginalFiles(@TempDir Path tempDir) throws IOException {
		// the blank lines are skipped by the parser but they count in the file
		Path oldLog = Files.writeString(tempDir.resolve("old.log"), "first\n\ngone\nlast\n");
		Path newLog = Files.writeString(tempDir.resolve("new.log"), "first\n" + "\n".repeat(8) + "added\nlast\n");
		String text = run(oldLog, newLog, "-o", "client.console.deleted", "true", "-o", "client.console.unchanged", "true");
		assertTrue(text.contains("+ 10 added"), text);
		assertTrue(text.contains("- 03 gone"), text);
		assertTrue(text.contains("= 04 last") && text.contains("  11 last"), text);
	}

	@Test
	void separatesGroupsWithABlankLine(@TempDir Path tempDir) throws IOException {
		Path oldLog = Files.writeString(tempDir.resolve("old.log"), "first\nlast\n");
		Path newLog = Files.writeString(tempDir.resolve("new.log"), "one\ntwo\nfirst\nthree\nlast\n");
		String text = run(oldLog, newLog).replace(System.lineSeparator(), "\n");
		assertEquals("\t+ 1 one\n\t+ 2 two\n\n\t+ 4 three\n", text);
	}

	@Test
	void explainsAnEmptyResult(@TempDir Path tempDir) throws IOException {
		Path log = Files.writeString(tempDir.resolve("same.log"), "first\nlast\n");
		ByteArrayOutputStream errors = new ByteArrayOutputStream();
		PrintStream original = System.err;
		System.setErr(new PrintStream(errors, true, StandardCharsets.UTF_8));
		try {
			assertEquals("", run(log, log));
		} finally {
			System.setErr(original);
		}
		assertTrue(errors.toString(StandardCharsets.UTF_8).startsWith("No added lines."), errors.toString(StandardCharsets.UTF_8));
	}

	private static String run(Path oldLog, Path newLog, String... options) {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		PrintStream original = System.out;
		System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
		try {
			CiDiff.main(Stream.concat(Stream.of(oldLog.toString(), newLog.toString(), "-o", "differ", "LCS", "-o", "client", "CONSOLE"),
					Stream.of(options)).toArray(String[]::new));
		} finally {
			System.setOut(original);
		}
		return output.toString(StandardCharsets.UTF_8);
	}
}
