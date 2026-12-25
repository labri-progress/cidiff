package org.github.cidiff.clients.tui;

import org.github.cidiff.clients.tui.AlignedLog.Range;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Hides the long unchanged parts of the logs. What is displayed is a list of items, which are either a row or a
 * closed fold. A closed fold is identified by its first row.
 */
public final class Folds {

	/** Unchanged rows kept around the changes. */
	static final int CONTEXT = 3;
	/** Hiding fewer rows is not worth a fold. */
	private static final int MIN_SIZE = 4;

	private final int rowCount;
	private final List<Range> folds = new ArrayList<>();
	private final boolean[] open;
	/** The first row of each displayed item, in order. */
	private int[] items;

	public Folds(int rowCount, List<Range> hunks) {
		this.rowCount = rowCount;
		int start = 0;
		for (Range hunk : hunks) {
			add(start, hunk.start() - CONTEXT);
			start = hunk.end() + CONTEXT;
		}
		add(start, rowCount);
		open = new boolean[folds.size()];
		update();
	}

	private void add(int start, int end) {
		if (end - start >= MIN_SIZE)
			folds.add(new Range(start, end));
	}

	private void update() {
		int[] rows = new int[rowCount];
		int size = 0;
		int fold = 0;
		for (int row = 0; row < rowCount; row++) {
			rows[size++] = row;
			while (fold < folds.size() && folds.get(fold).end() <= row)
				fold++;
			if (fold < folds.size() && !open[fold] && folds.get(fold).start() == row)
				row = folds.get(fold).end() - 1;
		}
		items = Arrays.copyOf(rows, size);
	}

	/** The number of displayed items. */
	public int size() {
		return items.length;
	}

	public int rowAt(int item) {
		return items[item];
	}

	/** The item that displays a row, which is a closed fold when the row is hidden. */
	int itemOf(int row) {
		int item = Arrays.binarySearch(items, row);
		return item >= 0 ? item : -item - 2;
	}

	/** The closed fold hiding a row, or null. */
	public Range closedAt(int row) {
		int fold = indexOf(row);
		return fold < 0 || open[fold] ? null : folds.get(fold);
	}

	private int indexOf(int row) {
		for (int i = 0; i < folds.size(); i++) {
			if (folds.get(i).contains(row))
				return i;
		}
		return -1;
	}

	/** Makes a row visible. */
	void reveal(int row) {
		if (closedAt(row) != null)
			toggle(row);
	}

	/** Opens or closes the fold around a row, if there is one. */
	void toggle(int row) {
		int fold = indexOf(row);
		if (fold >= 0) {
			open[fold] = !open[fold];
			update();
		}
	}

	/** Opens all the folds, or closes them when they are all open. */
	void toggleAll() {
		boolean anyClosed = false;
		for (boolean isOpen : open)
			anyClosed |= !isOpen;
		Arrays.fill(open, anyClosed);
		update();
	}
}
