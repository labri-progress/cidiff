package org.github.cidiff.clients;

import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;
import org.github.cidiff.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class ConsoleClient extends AbstractDiffClient {

	static final String RED_FONT = "\033[0;31m";
	static final String GREEN_FONT = "\033[0;32m";
	static final String NO_COLOR_FONT = "\033[0m";
	static final String BOLD_FONT = "\033[0;1m";
	static final String REGULAR_FONT = "\033[0m";

	/** The index of the last printed line, or -1. */
	private int lastDisplayed = -1;

	public ConsoleClient(Pair<List<Line>> lines, Pair<List<Action>> actions) {
		super(lines, actions);
	}

	@Override
	public void execute(Options options) {
		int maxLineNumber = Stream.of(lines.left(), lines.right()).flatMap(List::stream).mapToInt(Line::lineNumber).max().orElse(0);
		int maxLineNumberSize = Integer.toString(maxLineNumber).length();
		String lineFormat = "%0" + maxLineNumberSize + "d";
		List<Line> left = lines.left();
		for (int i = 0; i < left.size(); i++) {
			Line leftLine = left.get(i);
			Action action = actions.left().get(i);

			if (action.type() == Action.Type.UPDATED) {
				if (options.consoleDisplayUpdated()) {
					separateGroups(leftLine.index());
					String[] leftTokens = Utils.split(action.left());
					String[] rightTokens = Utils.split(action.right());
					StringBuilder leftValue = new StringBuilder();
					StringBuilder rightValue = new StringBuilder();
					for (int k = 0; k < leftTokens.length; k++) {
						if (leftTokens[k].equals(rightTokens[k])) {
							leftValue.append(leftTokens[k]);
							rightValue.append(rightTokens[k]);
						} else {
							leftValue.append(color(BOLD_FONT) + leftTokens[k] + color(REGULAR_FONT));
							rightValue.append(color(BOLD_FONT) + rightTokens[k] + color(REGULAR_FONT));
						}
						leftValue.append(" ");
						rightValue.append(" ");
					}

					String leftLineNumber = String.format(lineFormat, action.left().lineNumber());
					String leftOutput = String.format("\t> %s %s", leftLineNumber, leftValue);
					System.out.println(leftOutput);
					String rightLineNumber = String.format(lineFormat, action.right().lineNumber());
					String rightOutput = String.format("\t  %s %s", rightLineNumber, rightValue);
					System.out.println(rightOutput);
				}
			} else if (action.type() == Action.Type.UNCHANGED) {
				if (options.consoleDisplayUnchanged()) {
					separateGroups(leftLine.index());
					String leftLineNumber = String.format(lineFormat, action.left().lineNumber());
					String leftOutput = String.format("\t= %s %s", leftLineNumber, action.left().value());
					System.out.println(leftOutput);
					String rightLineNumber = String.format(lineFormat, action.right().lineNumber());
					String rightOutput = String.format("\t  %s %s", rightLineNumber, action.right().value());
					System.out.println(rightOutput);
				}
			} else if (action.type() == Action.Type.DELETED) {
				if (options.consoleDisplayDeleted()) {
					separateGroups(leftLine.index());
					String leftLineNumber = String.format(lineFormat, action.left().lineNumber());
					String output = String.format("%s\t- %s %s%s", color(RED_FONT), leftLineNumber, action.left().value(), color(NO_COLOR_FONT));
					System.out.println(output);
				}
			}
		}

		if (lastDisplayed >= 0) {
			lastDisplayed = Integer.MAX_VALUE;  // the lines of the other log are another group
		}
		List<Line> right = lines.right();
		for (int i = 0; i < right.size(); i++) {
			Line rightLine = right.get(i);
			Action action = actions.right().get(i);
			if (action.type() == Action.Type.ADDED) {
				if (options.consoleDisplayAdded()) {
					separateGroups(rightLine.index());
					String rightlineNumber = String.format(lineFormat, action.right().lineNumber());
					String output = String.format("%s\t+ %s %s%s", color(GREEN_FONT), rightlineNumber, action.right().value(), color(NO_COLOR_FONT));
					System.out.println(output);
				}
			}
		}
		if (lastDisplayed < 0) {
			List<String> shown = new ArrayList<>();
			if (options.consoleDisplayAdded()) shown.add("added");
			if (options.consoleDisplayDeleted()) shown.add("deleted");
			if (options.consoleDisplayUpdated()) shown.add("updated");
			if (options.consoleDisplayUnchanged()) shown.add("unchanged");
			// on the error stream, because the standard output is for the lines
			System.err.println(shown.isEmpty() ? "No kind of line to show, see the client.console options."
					: "No " + String.join(" or ", shown) + " lines. Use -o client METRICS to count the other changes.");
		}
	}

	/** The codes are only for a terminal: they are noise in a file or for another program. */
	private static String color(String code) {
		return isTerminal() ? code : "";
	}

	private static boolean isTerminal() {
		return System.console() != null && System.console().isTerminal();
	}

	/** Prints a blank line before a line that does not follow the last printed one. */
	private void separateGroups(int index) {
		if (lastDisplayed >= 0 && lastDisplayed != index - 1) {
			System.out.println();
		}
		lastDisplayed = index;
	}
}
