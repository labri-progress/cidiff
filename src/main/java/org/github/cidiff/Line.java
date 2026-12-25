package org.github.cidiff;


import java.util.Objects;

/**
 * A line of text in a log.
 * We differentiate between the raw content, and the value of the line.
 * The value represent useful information of the line (and is usually smaller than the raw content).
 * <p>
 * An example of value could be "{@code Build completed in 10.2s}" from a raw content of "{@code 2023-11-20T15:43 Build completed in 10.2s}", where the timestamp have been filtered
 */
public class Line {

	private int index;
	private final int lineNumber;
	private final String raw;
	private final String value;
	private final long hash;

	/**
	 * Use this constructor when the parsed offset also identifies the source line.
	 * Parsers that skip or split lines should supply the source line number separately.
	 *
	 * @param index the offset in the parsed log, 0-indexed
	 * @param raw   the raw content of the line (the exact string written in the file)
	 * @param value the useful information of the line
	 * @param hash  the hash of the raw content
	 */
	public Line(int index, String raw, String value, long hash) {
		this(index, index + 1, raw, value, hash);
	}

	/**
	 * @param index the offset used by the matcher, 0-indexed
	 * @param lineNumber the physical source line, 1-indexed
	 * @param raw the original text of the log record
	 * @param value the text used for matching
	 */
	public Line(int index, int lineNumber, String raw, String value) {
		this(index, lineNumber, raw, value, raw.hashCode());
	}

	private Line(int index, int lineNumber, String raw, String value, long hash) {
		this.index = index;
		this.lineNumber = lineNumber;
		this.raw = raw;
		this.value = value;
		this.hash = hash;
	}

	/**
	 * Uses {@code index + 1} as the source line number.
	 *
	 * @param index the offset in the parsed log, 0-indexed
	 * @param raw   the raw content of the line (the exact string written in the file)
	 */
	public Line(int index, String raw) {
		this(index, raw, raw, raw.hashCode());
	}

	/**
	 * Uses {@code index + 1} as the source line number.
	 *
	 * @param index the offset in the parsed log, 0-indexed
	 * @param raw   the raw content of the line (the exact string written in the file)
	 * @param value the useful information of the line
	 */
	public Line(int index, String raw, String value) {
		this(index, raw, value, raw.hashCode());
	}

	/**
	 * Determine if two lines have the same value
	 *
	 * @param line the other line
	 * @return true if the values of the lines are equals
	 */
	public boolean hasSameValue(Line line) {
		return value().equals(line.value());
	}

	/**
	 * @return true if the line is an empty line.
	 */
	public boolean isEmpty() {
		return this.raw.isEmpty() && this.value.isEmpty() && this.hash == 0;
	}

	public String displayValue() {
		return this.lineNumber + " " + this.value.replace("\\t", "    ");
	}

	/**
	 * @return the current zero-based offset used by the matcher or display
	 */
	public int index() {
		return index;
	}

	public void setIndex(int index) {
		this.index = index;
	}

	/** @return the physical line number in the source file, starting at 1 */
	public int lineNumber() {
		return lineNumber;
	}

	public String raw() {
		return raw;
	}

	public String value() {
		return value;
	}

	public long hash() {
		return hash;
	}

	@Override
	public boolean equals(Object obj) {
		if (obj == this) return true;
		if (obj == null || obj.getClass() != this.getClass()) return false;
		var that = (Line) obj;
		return this.index == that.index &&
				Objects.equals(this.raw, that.raw) &&
				Objects.equals(this.value, that.value) &&
				this.hash == that.hash;
	}

	@Override
	public int hashCode() {
		return Objects.hash(index, raw, value, hash);
	}

	@Override
	public String toString() {
		return "Line[" +
				"index=" + index + ", " +
				"raw=" + raw + ", " +
				"value=" + value + ", " +
				"hash=" + hash + ']';
	}

}
