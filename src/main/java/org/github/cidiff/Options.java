package org.github.cidiff;

import picocli.CommandLine;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.ParseResult;

import java.util.EnumSet;
import java.util.Set;

/**
 * The options shared by the commands. The initial value of a field is the default value of its option.
 */
public final class Options {

	/** The place of the options in the help, see {@link CiDiff}. */
	static final int INPUT = 100;
	static final int OUTPUT = 200;
	static final int ALGORITHM = 300;

	/** The kinds of lines that the console client can print. */
	public enum Shown { ADDED, DELETED, UPDATED, UNCHANGED }

	@Option(names = {"-p", "--parser"}, order = INPUT, paramLabel = "NAME",
			description = "How to read the logs: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}). Use GITHUB for the logs of GitHub Actions.")
	private LogParser.Type parser = LogParser.Type.TRIMMING;

	@Option(names = "--trim", order = INPUT + 1, paramLabel = "N",
			description = "Number of characters to ignore at the start of each line, with the TRIMMING parser (default: ${DEFAULT-VALUE}).")
	private int trim = 0;

	@Option(names = "--keep-empty-lines", order = INPUT + 2, description = "Also compare the empty lines.")
	private boolean keepEmptyLines = false;

	@Option(names = {"-c", "--client"}, order = OUTPUT, paramLabel = "NAME",
			description = "How to show the result: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
	private DiffClient.Type client = DiffClient.Type.CONSOLE;

	@Option(names = {"-o", "--output"}, order = OUTPUT + 1, paramLabel = "FILE",
			description = "The file to write, with the HTML and FILTERED_HTML clients (default: ${DEFAULT-VALUE}).")
	private String output = "diff.html";

	@Option(names = "--show", order = OUTPUT + 2, paramLabel = "KIND", split = ",",
			description = "The lines to print with the CONSOLE client, separated by commas: ${COMPLETION-CANDIDATES} (default: ADDED).")
	private Set<Shown> shown = EnumSet.of(Shown.ADDED);

	@Option(names = "--limit", order = OUTPUT + 3, paramLabel = "N",
			description = "Maximum number of characters with the LLM client, or 0 for no limit (default: ${DEFAULT-VALUE}).")
	private int limit = 20_000;

	@Option(names = "--differ", order = ALGORITHM, paramLabel = "NAME",
			description = "The diff algorithm: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
	private LogDiffer.Algorithm differ = LogDiffer.Algorithm.SEED;

	@Option(names = "--metric", order = ALGORITHM + 1, paramLabel = "NAME",
			description = "The similarity of two lines: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
	private Metric metric = Metric.LOGSIM;

	@Option(names = "--rewrite-min", order = ALGORITHM + 2, paramLabel = "X",
			description = "Minimum similarity of two lines to see them as updated (default: ${DEFAULT-VALUE}).")
	private double rewriteMin = 0.5;

	@Option(names = "--qgram-min", order = ALGORITHM + 3, paramLabel = "X",
			description = "Minimum q-gram similarity of two tokens to see them as similar (default: ${DEFAULT-VALUE}).")
	private double qGramMin = 0.6;

	@Option(names = "--no-merge-seeds", order = ALGORITHM + 4, description = "Do not merge the adjacent seeds, with the SEED algorithm.")
	private boolean noMergeSeeds = false;

	@Option(names = "--no-second-search", order = ALGORITHM + 5,
			description = "Do not search unique lines a second time, with the SEED algorithm.")
	private boolean noSecondSearch = false;

	public Options() {}

	/** Options with other default values than the usual ones. */
	Options(LogParser.Type parser, DiffClient.Type client) {
		this.parser = parser;
		this.client = client;
	}

	/** Reads options written as on the command line. */
	public static Options parse(String... args) {
		return new Options().with(args);
	}

	/** Changes the given options, written as on the command line. */
	Options with(String... args) {
		CiDiff.configure(new CommandLine(this)).parseArgs(args);
		return this;
	}

	/** Rejects the options that the chosen parser or client would ignore. */
	void rejectIgnored(CommandLine command) {
		ParseResult result = command.getParseResult();
		if (result.hasMatchedOption("--trim") && parser != LogParser.Type.TRIMMING)
			throw new ParameterException(command, "--trim only works with --parser trimming");
		if (result.hasMatchedOption("--output") && client != DiffClient.Type.HTML && client != DiffClient.Type.FILTERED_HTML)
			throw new ParameterException(command, "--output only works with --client html or filtered_html");
		if (result.hasMatchedOption("--show") && client != DiffClient.Type.CONSOLE)
			throw new ParameterException(command, "--show only works with --client console");
		if (result.hasMatchedOption("--limit") && client != DiffClient.Type.LLM)
			throw new ParameterException(command, "--limit only works with --client llm");
	}

	public DiffClient.Type clientType() {
		return client;
	}

	public LogDiffer.Algorithm algorithm() {
		return differ;
	}

	public LogParser.Type parser() {
		return parser;
	}

	public Metric metric() {
		return metric;
	}

	public double rewriteMin() {
		return rewriteMin;
	}

	public double qGramMin() {
		return qGramMin;
	}

	public boolean mergeAdjacentLines() {
		return !noMergeSeeds;
	}

	public boolean secondSearch() {
		return !noSecondSearch;
	}

	public boolean skipEmptyLines() {
		return !keepEmptyLines;
	}

	public int parserDefaultTrim() {
		return trim;
	}

	public boolean shows(Shown kind) {
		return shown.contains(kind);
	}

	public String htmlOutput() {
		return output;
	}

	public int llmLimit() {
		return limit;
	}

}
