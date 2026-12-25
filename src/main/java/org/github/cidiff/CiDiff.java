package org.github.cidiff;

import org.github.cidiff.clients.AbstractDiffClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Set;

public final class CiDiff {

	private CiDiff() {}

	public static void main(String[] args) {
		if (args.length == 0 || Arrays.stream(args).anyMatch(arg -> arg.equals("-h") || arg.equals("--help"))) {
			System.out.println(Options.getDescription());
			return;
		}
		if (args[0].equals("gh")) {
			GitHubLogs.main(Arrays.copyOfRange(args, 1, args.length));
			return;
		}
		if (args.length == 1 || args[0].equals("-o") || args[1].equals("-o")) {
			fail("Give two logs to compare: cidiff <left_log_path> <right_log_path>");
			return;
		}
		String leftFile = args[0];
		String rightFile = args[1];
		Options options;
		try {
			options = Options.from(parseOptions(args));
		} catch (IllegalArgumentException e) {
			fail(e.getMessage());
			return;
		}
		for (String file : new String[]{leftFile, rightFile}) {
			if (!Files.isReadable(Path.of(file)) || Files.isDirectory(Path.of(file))) {
				fail("Cannot read the log: " + file);
				return;
			}
		}
		DiffClient.Type clientType = options.clientType();

		LogDiffer differ = options.algorithm().construct();
//		var processor = DiffProcessor.get(Options.getInstance().getPostProcessor());
		LogParser parser = options.parser().construct();
		Pair<List<Line>> lines = parser.parse(leftFile, rightFile, options);
		List<Line> leftLines = lines.left();
		List<Line> rightLines = lines.right();

//		for (LogFilter.Type type : Options.getInstance().getFilters()) {
//			LogFilter filter = LogFilter.get(type);
//			filter.filter(leftLines);
//			filter.filter(rightLines);
//		}
		Pair<List<Action>> actions = differ.diff(leftLines, rightLines, options);
//		processor.process(lines, actions);
		DiffClient client = clientType.construct(new Pair<>(leftLines, rightLines), actions);
		if (client instanceof AbstractDiffClient abstractClient)
			abstractClient.files = new Pair<>(leftFile, rightFile);
		client.execute(options);
	}

	private static void fail(String message) {
		System.err.println(message);
		System.exit(1);
	}

	public static Properties parseOptions(String[] args) {
		final Set<String> allOptions = Options.allOptions();
		final Properties options = new Properties();
		if (args.length > 2) {
			if ((args.length - 2) % 3 != 0) {
				System.out.println(Arrays.toString(args));
				throw new IllegalArgumentException("Wrong number of arguments " + args.length);
			}
			for (int i = 2; i < args.length; i = i + 3) {
				final String option = args[i];
				if (!"-o".equals(option))
					throw new IllegalArgumentException("Illegal option flag: " + option);

				final String key = args[i + 1];
				if (!allOptions.contains(key))
					throw new IllegalArgumentException("Illegal option: " + key);

				final String value = args[i + 2];
				options.setProperty(key, value);
			}
		}
		return options;
	}
}
