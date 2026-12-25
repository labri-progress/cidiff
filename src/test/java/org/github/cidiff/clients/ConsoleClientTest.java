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

import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleClientTest {

	@Test
	void showsTheLineNumbersOfTheOriginalFiles(@TempDir Path tempDir) throws IOException {
		// the blank lines are skipped by the parser but they count in the file
		Path oldLog = Files.writeString(tempDir.resolve("old.log"), "first\n\ngone\nlast\n");
		Path newLog = Files.writeString(tempDir.resolve("new.log"), "first\n" + "\n".repeat(8) + "added\nlast\n");
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		PrintStream original = System.out;
		System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
		try {
			CiDiff.main(new String[]{oldLog.toString(), newLog.toString(), "-o", "differ", "LCS", "-o", "client", "CONSOLE",
					"-o", "client.console.deleted", "true", "-o", "client.console.unchanged", "true"});
		} finally {
			System.setOut(original);
		}
		String text = output.toString(StandardCharsets.UTF_8);
		assertTrue(text.contains("+ 10 added"), text);
		assertTrue(text.contains("- 03 gone"), text);
		assertTrue(text.contains("= 04 last") && text.contains("  11 last"), text);
	}
}
