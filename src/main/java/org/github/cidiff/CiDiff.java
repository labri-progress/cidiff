package org.github.cidiff;

import org.github.cidiff.clients.AbstractDiffClient;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Help;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;
import picocli.CommandLine.UnmatchedArgumentException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

@Command(name = "cidiff", subcommands = {GitHubCommand.class, ActionCommand.class}, sortOptions = false, usageHelpWidth = 100, versionProvider = CiDiff.Version.class,
		customSynopsis = {"cidiff PASSING_LOG FAILING_LOG [OPTIONS]", "       cidiff gh [OWNER/REPO | RUN_URL] [OPTIONS]"},
		description = "Finds why your CI build broke without reading the whole log.",
		commandListHeading = "%nCommands:%n",
		footer = {"", "The names can be written in lowercase, for example: cidiff pass.log fail.log -p github -c html"})
public final class CiDiff implements Callable<Integer> {

	@Spec
	private CommandSpec spec;

	@Parameters(arity = "0..2", paramLabel = "LOG", description = "The passing log, then the failing one.")
	private List<String> logs = List.of();

	@Mixin
	private Options options;

	@Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help.")
	private boolean help;

	@Option(names = {"-V", "--version"}, versionHelp = true, description = "Show the version.")
	private boolean version;

	private CiDiff() {}

	/** Reads the version that Gradle writes in the jar. */
	static final class Version implements CommandLine.IVersionProvider {
		@Override
		public String[] getVersion() {
			String version = CiDiff.class.getPackage().getImplementationVersion();
			return new String[]{"cidiff " + (version == null ? "dev" : version)};
		}
	}

	public static void main(String[] args) {
		int code = execute(args);
		// the tests call this method, and exiting would stop them
		if (code != 0)
			System.exit(code);
	}

	static int execute(String... args) {
		CommandLine command = commandLine();
		if (args.length == 0) {
			command.usage(System.out);
			return 0;
		}
		return command.execute(args);
	}

	static CommandLine commandLine() {
		return configure(new CommandLine(new CiDiff()));
	}

	/** Applies the same settings to a command and its subcommands. */
	static CommandLine configure(CommandLine command) {
		command.setCaseInsensitiveEnumValuesAllowed(true);
		// a file can start with @
		command.setExpandAtFiles(false);
		command.setParameterExceptionHandler((e, args) -> {
			System.err.println(e.getMessage());
			UnmatchedArgumentException.printSuggestions(e, e.getCommandLine().getErr());
			System.err.println("Run " + e.getCommandLine().getCommandSpec().qualifiedName() + " --help to list the options.");
			return 1;
		});
		groupOptions(command);
		command.getSubcommands().values().forEach(CiDiff::groupOptions);
		return command;
	}

	/** Lists the options under a title for each group. */
	private static void groupOptions(CommandLine command) {
		command.getHelpSectionMap().put(CommandLine.Model.UsageMessageSpec.SECTION_KEY_OPTION_LIST, CiDiff::optionList);
	}

	private static String optionList(Help help) {
		Map<Integer, String> titles = Map.of(0, "General", Options.INPUT, "Input", Options.OUTPUT, "Output", Options.ALGORITHM, "Algorithm");
		// the options that do not belong to a group have no order, which is -1
		Map<Integer, List<OptionSpec>> groups = help.commandSpec().options().stream()
				.collect(Collectors.groupingBy(option -> Math.max(0, option.order()) / 100 * 100, TreeMap::new, Collectors.toList()));
		StringBuilder text = new StringBuilder();
		groups.forEach((group, options) -> {
			options.sort((a, b) -> Integer.compare(a.order(), b.order()));
			text.append(System.lineSeparator()).append(titles.get(group)).append(":").append(System.lineSeparator())
					.append(help.optionListExcludingGroups(options));
		});
		return text.toString();
	}

	@Override
	public Integer call() {
		if (logs.size() != 2)
			throw new ParameterException(spec.commandLine(), "Give two logs to compare: cidiff PASSING_LOG FAILING_LOG");
		options.rejectIgnored(spec.commandLine());
		for (String file : logs) {
			if (!Files.isReadable(Path.of(file)) || Files.isDirectory(Path.of(file))) {
				System.err.println("Cannot read the log: " + file);
				return 1;
			}
		}
		run(logs.get(0), logs.get(1), options);
		return 0;
	}

	/** Compares two logs and shows the result. */
	static void run(String leftFile, String rightFile, Options options) {
		Comparison comparison = compare(leftFile, rightFile, options);
		show(options.clientType().construct(comparison.lines(), comparison.actions()), new Pair<>(leftFile, rightFile), options);
	}

	record Comparison(Pair<List<Line>> lines, Pair<List<Action>> actions) {}

	static Comparison compare(String leftFile, String rightFile, Options options) {
		LogParser parser = options.parser().construct();
		Pair<List<Line>> lines = parser.parse(leftFile, rightFile, options);
		LogDiffer differ = options.algorithm().construct();
		return new Comparison(lines, differ.diff(lines.left(), lines.right(), options));
	}

	/** @param names how to call the two logs */
	static void show(DiffClient client, Pair<String> names, Options options) {
		if (client instanceof AbstractDiffClient abstractClient)
			abstractClient.files = names;
		client.execute(options);
	}
}
