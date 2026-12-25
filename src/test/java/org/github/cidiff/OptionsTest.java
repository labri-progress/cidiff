package org.github.cidiff;

import org.github.cidiff.Options.Shown;
import org.junit.jupiter.api.Test;
import picocli.CommandLine.ParameterException;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class OptionsTest {

	@Test
	void hasDefaultValues() {
		for (Options options : List.of(new Options(), Options.parse())) {
			// the tests may run in a terminal
			assertTrue(Set.of(DiffClient.Type.CONSOLE, DiffClient.Type.TUI).contains(options.clientType()));
			assertEquals(LogDiffer.Algorithm.SEED, options.algorithm());
			assertEquals(LogParser.Type.AUTO, options.parser());
			assertEquals(Metric.LOGSIM, options.metric());
			assertEquals(0.5, options.rewriteMin());
			assertEquals(0.6, options.qGramMin());
			assertTrue(options.mergeAdjacentLines());
			assertTrue(options.secondSearch());
			assertTrue(options.skipEmptyLines());
			assertEquals(0, options.parserDefaultTrim());
			assertTrue(options.shows(Shown.ADDED));
			assertFalse(options.shows(Shown.DELETED));
			assertFalse(options.shows(Shown.UPDATED));
			assertFalse(options.shows(Shown.UNCHANGED));
			assertEquals("diff.html", options.htmlOutput());
			assertEquals(20_000, options.llmLimit());
		}
	}

	@Test
	void readsEveryOption() {
		Options options = Options.parse("--client", "html", "--differ", "lcs", "--parser", "github", "--metric", "equality",
				"--rewrite-min", "0.7", "--qgram-min=0.4", "--no-merge-seeds", "--no-second-search", "--keep-empty-lines",
				"--trim", "19", "--show", "deleted,updated", "--output", "report.html", "--limit", "500");
		assertEquals(DiffClient.Type.HTML, options.clientType());
		assertEquals(LogDiffer.Algorithm.LCS, options.algorithm());
		assertEquals(LogParser.Type.GITHUB, options.parser());
		assertEquals(Metric.EQUALITY, options.metric());
		assertEquals(0.7, options.rewriteMin());
		assertEquals(0.4, options.qGramMin());
		assertFalse(options.mergeAdjacentLines());
		assertFalse(options.secondSearch());
		assertFalse(options.skipEmptyLines());
		assertEquals(19, options.parserDefaultTrim());
		assertFalse(options.shows(Shown.ADDED));
		assertTrue(options.shows(Shown.DELETED));
		assertTrue(options.shows(Shown.UPDATED));
		assertEquals("report.html", options.htmlOutput());
		assertEquals(500, options.llmLimit());
	}

	@Test
	void selectsTheParserAndTheClientOfTheOption() {
		assertEquals(LogParser.Type.TRIMMING, Options.parse("--trim", "3").parser());
		assertEquals(DiffClient.Type.HTML, Options.parse("-o", "report.html").clientType());
		assertEquals(DiffClient.Type.FILTERED_HTML, Options.parse("-o", "report.html", "-c", "filtered_html").clientType());
		assertEquals(DiffClient.Type.CONSOLE, Options.parse("--show", "deleted").clientType());
		assertEquals(DiffClient.Type.LLM, Options.parse("--limit", "0").clientType());
	}

	@Test
	void readsShortNames() {
		Options options = Options.parse("-c", "FILTERED_HTML", "-p", "GITHUB", "-o", "report.html");
		assertEquals(DiffClient.Type.FILTERED_HTML, options.clientType());
		assertEquals(LogParser.Type.GITHUB, options.parser());
		assertEquals("report.html", options.htmlOutput());
	}

	@Test
	void explainsWrongValues() {
		for (String option : List.of("--client", "--differ", "--parser", "--metric", "--show", "--trim", "--limit", "--rewrite-min", "--qgram-min")) {
			String message = assertThrows(ParameterException.class, () -> Options.parse(option, "wrong")).getMessage();
			assertTrue(message.contains(option) && message.contains("wrong"), message);
		}
		String message = assertThrows(ParameterException.class, () -> Options.parse("--parser", "wrong")).getMessage();
		assertTrue(message.contains("GITHUB"), message);
	}
}
