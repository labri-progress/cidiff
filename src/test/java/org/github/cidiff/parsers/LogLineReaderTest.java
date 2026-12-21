package org.github.cidiff.parsers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LogLineReaderTest {
	@Test
	void readsLongRecordsAndCrLfAcrossBufferBoundaries(@TempDir Path tempDir) throws IOException {
		String first = "x".repeat(8191);
		String last = "y".repeat(8193);
		Path log = Files.writeString(tempDir.resolve("job.log"), first + "\r\nprogress\rmessage\r\n" + last);
		try (LogLineReader reader = new LogLineReader(log.toString())) {
			assertEquals(first, reader.readLine());
			assertEquals(1, reader.lineNumber());
			assertEquals("progress", reader.readLine());
			assertEquals(2, reader.lineNumber());
			assertEquals("message", reader.readLine());
			assertEquals(2, reader.lineNumber());
			assertEquals(last, reader.readLine());
			assertEquals(3, reader.lineNumber());
			assertNull(reader.readLine());
		}
	}
}
