package org.github.cidiff.parsers;

import java.io.Closeable;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;

/** Reads CR, CRLF, and LF records for matching while counting physical lines by LF. */
final class LogLineReader implements Closeable {
	private final Reader input;
	private final char[] buffer = new char[8192];
	private int position;
	private int limit;
	private int lineNumber;
	private int nextLineNumber = 1;

	LogLineReader(String file) throws IOException {
		input = new FileReader(file);
	}

	String readLine() throws IOException {
		lineNumber = nextLineNumber;
		StringBuilder prefix = null;
		while (hasInput()) {
			int start = position;
			while (position < limit && buffer[position] != '\n' && buffer[position] != '\r') {
				position++;
			}
			int length = position - start;
			if (position < limit) {
				String line = prefix == null ? new String(buffer, start, length) : prefix.append(buffer, start, length).toString();
				char terminator = buffer[position++];
				if (terminator == '\n') {
					nextLineNumber++;
				} else if (hasInput() && buffer[position] == '\n') {
					position++;
					nextLineNumber++;
				}
				return line;
			}
			if (prefix == null) {
				prefix = new StringBuilder();
			}
			prefix.append(buffer, start, length);
		}
		return prefix == null ? null : prefix.toString();
	}

	int lineNumber() {
		return lineNumber;
	}

	private boolean hasInput() throws IOException {
		if (position == limit) {
			limit = input.read(buffer);
			position = 0;
		}
		return limit > 0;
	}

	@Override
	public void close() throws IOException {
		input.close();
	}
}
