package org.github.cidiff;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class OptionsTest {

	@Test
	void setup() {
		// check defaults
		Options opt = new Options();
		assertEquals(DiffClient.Type.CONSOLE, opt.clientType());
		assertEquals(LogDiffer.Algorithm.SEED, opt.algorithm());
		assertEquals(LogParser.Type.TRIMMING, opt.parser());
		assertEquals(0.5, opt.rewriteMin());
		assertEquals(true, opt.skipEmptyLines());
		assertEquals(0, opt.parserDefaultTrim());
		assertEquals(false, opt.consoleDisplayUpdated());
		assertEquals(false, opt.consoleDisplayUnchanged());
		assertEquals(true, opt.consoleDisplayAdded());
		assertEquals(false, opt.consoleDisplayDeleted());
		assertEquals("diff.html", opt.htmlOutput());
		assertEquals(20_000, opt.llmLimit());
		// check custom properties with good values
		Properties properties = new Properties();
		properties.setProperty("client", "HTML");
		properties.setProperty("differ", "SEED");
		properties.setProperty("parser", "GITHUB");
		properties.setProperty("differ.rewrite_min", "0.6");
		properties.setProperty("parser.skip_empty", "false");
		properties.setProperty("parser.trimming.trim", "19");
		properties.setProperty("client.console.updated", "true");
		properties.setProperty("client.console.unchanged", "true");
		properties.setProperty("client.console.added", "false");
		properties.setProperty("client.console.deleted", "false");
		properties.setProperty("client.html.output", "report.html");
		properties.setProperty("client.llm.limit", "500");
		Options fromProperties = Options.from(properties);
		assertEquals(DiffClient.Type.HTML, fromProperties.clientType());
		assertEquals(LogDiffer.Algorithm.SEED, fromProperties.algorithm());
		assertEquals(LogParser.Type.GITHUB, fromProperties.parser());
		assertEquals(0.6, fromProperties.rewriteMin());
		assertEquals(false, fromProperties.skipEmptyLines());
		assertEquals(19, fromProperties.parserDefaultTrim());
		assertEquals(true, fromProperties.consoleDisplayUpdated());
		assertEquals(true, fromProperties.consoleDisplayUnchanged());
		assertEquals(false, fromProperties.consoleDisplayAdded());
		assertEquals(false, fromProperties.consoleDisplayDeleted());
		assertEquals("report.html", fromProperties.htmlOutput());
		assertEquals(500, fromProperties.llmLimit());
		// check custom properties with wrong values throws errors
		assertThrows(IllegalArgumentException.class, () ->Options.from(properties("client", "wrong")));
		assertThrows(IllegalArgumentException.class, () ->Options.from(properties("differ", "wrong")));
		assertThrows(IllegalArgumentException.class, () ->Options.from(properties("parser", "wrong")));
		assertThrows(NumberFormatException.class, () ->Options.from(properties("differ.rewrite_min", "wrong")));
		assertThrows(NumberFormatException.class, () ->Options.from(properties("parser.trimming.trim", "wrong")));
		// this ones should default to false with "wrong" values
		Properties wrongProperties = new Properties();
		wrongProperties.setProperty("parser.skip_empty", "wrong");
		wrongProperties.setProperty("client.console.updated", "wrong");
		wrongProperties.setProperty("client.console.unchanged", "wrong");
		wrongProperties.setProperty("client.console.added", "wrong");
		wrongProperties.setProperty("client.console.deleted", "wrong");
		Options fromWrongProperties = Options.from(wrongProperties);
		assertEquals(false, fromWrongProperties.skipEmptyLines());
		assertEquals(false, fromWrongProperties.consoleDisplayUpdated());
		assertEquals(false, fromWrongProperties.consoleDisplayUnchanged());
		assertEquals(false, fromWrongProperties.consoleDisplayAdded());
		assertEquals(false, fromWrongProperties.consoleDisplayDeleted());
		// there is no wrong values for this option
		Options options = Options.from(properties("client.html.output", "there is no wrong value for this"));
		assertEquals("there is no wrong value for this", options.htmlOutput());
	}

	@Test
	void wrongValuesAreExplained() {
		Exception unknown = assertThrows(IllegalArgumentException.class, () -> Options.from(properties("parser", "github")));
		assertEquals("Unknown parser: github. Choose one of " + String.join(", ",
				Arrays.stream(LogParser.Type.values()).map(Enum::name).toList()), unknown.getMessage());
		for (String option : new String[]{"client", "differ", "metric"}) {
			Exception e = assertThrows(IllegalArgumentException.class, () -> Options.from(properties(option, "wrong")));
			assertTrue(e.getMessage().startsWith("Unknown " + option + ": wrong. Choose one of "), e.getMessage());
		}
		Exception number = assertThrows(NumberFormatException.class, () -> Options.from(properties("differ.rewrite_min", "wrong")));
		assertEquals("Wrong number for differ.rewrite_min: wrong", number.getMessage());
	}

	private static Properties properties(String key, String value) {
		Properties properties = new Properties();
		properties.setProperty(key, value);
		return properties;
	}

	@Test
	void allOptions() {
		Set<String> allOptions = Options.allOptions();
		assertTrue(allOptions.contains("differ"));
		assertTrue(allOptions.contains("differ.rewrite_min"));
		assertTrue(allOptions.contains("differ.seed.merge_seeds"));
		assertTrue(allOptions.contains("differ.seed.second_search"));
		assertTrue(allOptions.contains("parser"));
		assertTrue(allOptions.contains("parser.skip_empty"));
		assertTrue(allOptions.contains("parser.trimming.trim"));
		assertTrue(allOptions.contains("client"));
		assertTrue(allOptions.contains("client.console.updated"));
		assertTrue(allOptions.contains("client.console.unchanged"));
		assertTrue(allOptions.contains("client.console.added"));
		assertTrue(allOptions.contains("client.console.deleted"));
		assertTrue(allOptions.contains("client.html.output"));
		assertTrue(allOptions.contains("client.llm.limit"));
		assertFalse(allOptions.contains("random name that should not be present"));
	}

	@Test
	void descriptionListsAllValues() {
		String description = Options.getDescription();
		for (Enum<?>[] values : new Enum<?>[][]{DiffClient.Type.values(), LogDiffer.Algorithm.values(), LogParser.Type.values(), Metric.values()}) {
			for (Enum<?> value : values) {
				assertTrue(description.contains(value.name()), value.name());
			}
		}
	}
}
