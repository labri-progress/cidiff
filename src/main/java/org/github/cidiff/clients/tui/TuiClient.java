package org.github.cidiff.clients.tui;

import dev.tamboui.tui.TuiConfig;
import dev.tamboui.tui.TuiRunner;
import dev.tamboui.tui.event.KeyEvent;
import org.github.cidiff.Action;
import org.github.cidiff.Line;
import org.github.cidiff.Options;
import org.github.cidiff.Pair;
import org.github.cidiff.clients.AbstractDiffClient;

import java.io.Console;
import java.util.List;

/**
 * Shows both logs side by side in the terminal.
 */
public final class TuiClient extends AbstractDiffClient {

	public TuiClient(Pair<List<Line>> lines, Pair<List<Action>> actions) {
		super(lines, actions);
	}

	@Override
	public void execute(Options options) {
		Console console = System.console();
		if (console == null || !console.isTerminal())
			throw new IllegalStateException("The TUI client needs an interactive terminal, use the CONSOLE client instead");
		DiffScreen screen = new DiffScreen(new AlignedLog(lines, actions), files == null ? Pair.of("left", "right") : files);
		try (TuiRunner runner = TuiRunner.create(TuiConfig.builder().noTick().build())) {
			runner.run((event, r) -> {
				if (!(event instanceof KeyEvent key))
					return false;
				if (!screen.handle(key))
					r.quit();
				return true;
			}, screen::render);
		} catch (Exception e) {
			throw new IllegalStateException("The terminal interface failed", e);
		}
	}
}
