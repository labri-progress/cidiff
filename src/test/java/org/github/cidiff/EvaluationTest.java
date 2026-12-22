package org.github.cidiff;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class EvaluationTest {

	/** Fails when a change makes the default algorithm worse than in the paper. */
	@Test
	void isAsAccurateAsInThePaper() throws IOException {
		Evaluation.Result result = Evaluation.run(Evaluation.options(new Properties()));
		assertEquals(100, result.pairs());
		assertTrue(result.precision() >= 0.465, "precision: " + result.precision());
		assertTrue(result.recall() >= 0.905, "recall: " + result.recall());
	}
}
