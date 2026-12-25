package org.github.cidiff;

import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParseResult;
import picocli.CommandLine.Spec;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;

/**
 * The command line of <code>cidiff gh</code>. The logs are found by {@link GitHubLogs}.
 */
@Command(name = "gh", sortOptions = false, usageHelpWidth = 100,
		customSynopsis = "cidiff gh [OWNER/REPO | RUN_URL] [OPTIONS]",
		header = "Compare the latest failed job on GitHub Actions with the last time it passed.",
		description = {"", "Without argument, it looks at the current branch first, then at all the branches of the repository. "
				+ "It needs the GitHub command line tool."},
		footer = {"", "The names can be written in lowercase, for example: cidiff gh -c html"})
final class GitHubCommand implements Callable<Integer> {

	@Spec
	private CommandSpec spec;

	@Parameters(arity = "0..1", paramLabel = "TARGET", description = "OWNER/REPO, or the URL of a GitHub Actions run.")
	String target;

	@Option(names = {"-j", "--job"}, paramLabel = "NAME", description = "The job to compare (default: the first one that failed).")
	String job;

	@Option(names = {"-k", "--keep"}, paramLabel = "DIRECTORY",
			description = "Keep the logs in this directory, as pass.log and fail.log. They are deleted by default.")
	Path keep;

	@Mixin
	Options options = new Options(LogParser.Type.GITHUB,
			System.console() != null && System.console().isTerminal() ? DiffClient.Type.TUI : DiffClient.Type.CONSOLE);

	@Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help.")
	private boolean help;

	@Override
	public Integer call() {
		ParseResult before = spec.parent().commandLine().getParseResult();
		if (!before.matchedOptions().isEmpty() || !before.matchedPositionals().isEmpty())
			throw new ParameterException(spec.commandLine(), "Write gh first, then its options: cidiff gh [OWNER/REPO | RUN_URL] [OPTIONS]");
		options.rejectIgnored(spec.commandLine());
		try {
			GitHubLogs.Request request = GitHubLogs.Request.parse(target, job);
			Path directory = keep != null ? Files.createDirectories(keep) : Files.createTempDirectory("cidiff");
			Path passLog = directory.resolve("pass.log");
			Path failLog = directory.resolve("fail.log");
			if (keep == null) {
				// deleted in the reverse order
				directory.toFile().deleteOnExit();
				passLog.toFile().deleteOnExit();
				failLog.toFile().deleteOnExit();
			}
			new GitHubLogs(GitHubLogs::runGh).download(request, passLog, failLog);
			CiDiff.run(passLog.toString(), failLog.toString(), options);
			return 0;
		} catch (GitHubLogs.Failure e) {
			System.err.println(e.getMessage());
		} catch (IOException e) {
			System.err.println("Cannot download the logs: " + e.getMessage());
		}
		return 1;
	}
}
