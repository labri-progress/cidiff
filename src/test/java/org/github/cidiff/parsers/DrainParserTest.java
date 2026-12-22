package org.github.cidiff.parsers;

import org.github.cidiff.Drain;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DrainParserTest {

	@TempDir
	Path dir;

	private String log(String name, String... lines) throws IOException {
		return Files.write(dir.resolve(name), List.of(lines)).toString();
	}

	private List<String> templates(String... lines) throws IOException {
		return values(new DrainParser(new Drain()).parse(log("log", lines), new Options()));
	}

	private static List<String> values(List<Line> lines) {
		return lines.stream().map(Line::value).toList();
	}

	@Test
	void replacesLinesByTheirTemplate() throws IOException {
		String request = "LabSZ <*> input_userauth_request: invalid user <*> [preauth]";
		String failure = "LabSZ <*> Failed password for invalid user <*> from 0.0.0.0 port <*> ssh2";
		assertEquals(List.of(request, request, failure, failure, failure, request), templates(
				"LabSZ sshd[24206]: input_userauth_request: invalid user test9 [preauth]",
				"LabSZ sshd[24208]: input_userauth_request: invalid user webmaster [preauth]",
				"LabSZ sshd[24490]: Failed password for invalid user ftpuser from 0.0.0.0 port 62891 ssh2",
				"LabSZ sshd[24492]: Failed password for invalid user pi from 0.0.0.0 port 49289 ssh2",
				"LabSZ sshd[24501]: Failed password for invalid user ftpuser from 0.0.0.0 port 60836 ssh2",
				"LabSZ sshd[24245]: input_userauth_request: invalid user pgadmin [preauth]"));
	}

	@Test
	void groupsLinesAtTheThreshold() throws IOException {
		// 2 words out of 5 are the same, which is exactly the threshold of 0.4
		assertEquals(List.of("Run step <*> <*> <*>", "Run step <*> <*> <*>"), templates("Run step a b c", "Run step d e f"));
	}

	@Test
	void separatesLinesUnderTheThreshold() throws IOException {
		assertEquals(List.of("Run a b c", "Run d e f"), templates("Run a b c", "Run d e f"));
	}

	@Test
	void ignoresWildcardsOfTheLog() throws IOException {
		// only 1 word out of 5 is the same, because the wildcards do not count
		assertEquals(List.of("Run <*> <*> a b", "Run <*> <*> c d"), templates("Run <*> <*> a b", "Run <*> <*> c d"));
	}

	@Test
	void usesTheSameTemplatesInBothLogs() throws IOException {
		// the first log alone does not tell that the duration changes
		Pair<List<Line>> logs = new DrainParser(new Drain()).parse(log("left", "Done in 10 s"), log("right", "Done in 12 s"), new Options());
		assertEquals(List.of("Done in <*> s"), values(logs.left()));
		assertEquals(List.of("Done in <*> s"), values(logs.right()));
	}
}
