package org.github.cidiff;

import org.github.cidiff.clients.HtmlClient;
import org.github.cidiff.clients.LlmClient;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/**
 * The command of the GitHub action, see <code>action.yml</code>. It compares the failed jobs of a run, and writes the summary of
 * the page of the run and a web page for each job. It always succeeds, because a problem of CiDiff is not a problem of the project.
 */
@Command(name = "action", hidden = true)
final class ActionCommand implements Callable<Integer> {

	/** An action cannot repeat a step, so it has as many upload steps as reports. */
	static final int MAX_REPORTS = 5;
	private static final int MAX_LINES = 40;

	@Parameters(paramLabel = "RUN_URL")
	String url;

	@Option(names = "--job")
	String job;

	@Option(names = "--directory", required = true)
	Path directory;

	/** The number of times the run was started. The reports of each one need their own name. */
	@Option(names = "--attempt")
	int attempt = 1;

	GitHubLogs logs = new GitHubLogs(GitHubLogs::runGh);
	/** The log of a job may take a few seconds to be available. */
	long retryDelay = 5_000;

	@Override
	public Integer call() throws IOException {
		Files.createDirectories(directory);
		Files.writeString(directory.resolve("summary.md"), summary());
		return 0;
	}

	private String summary() {
		GitHubLogs.Request request;
		List<GitHubLogs.Job> jobs;
		try {
			request = GitHubLogs.Request.parse(url, null);
			jobs = logs.failedJobs(request);
		} catch (IOException | RuntimeException e) {
			return "CiDiff could not read the jobs of this run: " + escape(reason(e)) + "\n";
		}
		if (job != null && !job.isEmpty())
			jobs = jobs.stream().filter(failed -> failed.name().equals(job)).toList();
		if (jobs.isEmpty())
			return "CiDiff found no failed job to compare" + (job == null || job.isEmpty() ? "" : " with the name " + code(job)) + ".\n";
		StringBuilder summary = new StringBuilder();
		List<String> names = new ArrayList<>();
		for (int i = 0; i < Math.min(jobs.size(), MAX_REPORTS); i++) {
			GitHubLogs.Job failed = jobs.get(i);
			try {
				summary.append(compare(request, failed, i + 1, names));
			} catch (IOException | RuntimeException e) {
				if (!(e instanceof GitHubLogs.Failure))
					e.printStackTrace();
				summary.append("## ").append(code(failed.name())).append(" failed\n\nCiDiff could not compare its log. ").append(escape(reason(e))).append("\n\n");
			}
		}
		if (jobs.size() > MAX_REPORTS) {
			summary.append("CiDiff compares ").append(MAX_REPORTS).append(" jobs at most. These ones failed too: ")
					.append(jobs.stream().skip(MAX_REPORTS).map(failed -> code(failed.name())).collect(Collectors.joining(", "))).append("\n");
		}
		return summary.toString();
	}

	private String compare(GitHubLogs.Request run, GitHubLogs.Job failed, int number, List<String> names) throws IOException {
		Path passLog = Files.createTempFile("cidiff", ".log");
		Path failLog = Files.createTempFile("cidiff", ".log");
		try {
			GitHubLogs.Runs runs = download(new GitHubLogs.Request(run.repository(), run.run(), null, failed.id(), null), passLog, failLog);
			// each report is alone in its directory, because the upload step finds it with a pattern
			Path report = Files.createDirectories(directory.resolve("report-" + number)).resolve(reportName(failed.name(), names));
			Options options = Options.parse("--output", report.toString());
			// a comparison for each client, because they change the lines
			CiDiff.Comparison comparison = CiDiff.compare(passLog.toString(), failLog.toString(), options);
			List<String> lines = new LlmClient(comparison.lines(), comparison.actions()).failureLines(MAX_LINES);
			comparison = CiDiff.compare(passLog.toString(), failLog.toString(), options);
			CiDiff.show(new HtmlClient(comparison.lines(), comparison.actions()),
					new Pair<>("run " + runs.passed().id() + "/" + failed.name(), "run " + runs.failed().id() + "/" + failed.name()), options);
			String passed = "[the last run that passed](" + runs.passed().url() + ")";
			String link = "**[Open the full comparison](" + placeholder(number) + ")**\n\n";
			if (lines.isEmpty())
				return "## " + code(failed.name()) + " failed\n\nIts log has no new line compared with " + passed + ".\n\n" + link;
			String text = String.join("\n", lines);
			return "## Why " + code(failed.name()) + " failed\n\nThese lines are not in " + passed + ":\n\n"
					+ fence(text) + "text\n" + text + "\n" + fence(text) + "\n\n" + link;
		} finally {
			Files.delete(passLog);
			Files.delete(failLog);
		}
	}

	private GitHubLogs.Runs download(GitHubLogs.Request request, Path passLog, Path failLog) throws IOException {
		for (int tries = 1; ; tries++) {
			try {
				return logs.download(request, passLog, failLog);
			} catch (GitHubLogs.Failure e) {
				if (tries == 4 || !e.getMessage().contains("HTTP 404"))
					throw e;
			}
			try {
				Thread.sleep(retryDelay);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new GitHubLogs.Failure("Interrupted");
			}
		}
	}

	/** The address of a report is only known after its upload. The action replaces this text, or removes the line. */
	static String placeholder(int number) {
		return "CIDIFF_REPORT_" + number;
	}

	/** The name of a file is also the name shown on the page of the run, where it must be unique. */
	private String reportName(String jobName, List<String> names) {
		String base = "cidiff-" + jobName.replaceAll("[^A-Za-z0-9]+", "-").replaceAll("^-|-$", "") + (attempt > 1 ? "-attempt-" + attempt : "");
		String name = base;
		for (int i = 2; names.contains(name); i++)
			name = base + "-" + i;
		names.add(name);
		return name + ".html";
	}

	/** A longer fence than the ones of the log, which could otherwise end the block. */
	private static String fence(String text) {
		String fence = "```";
		while (text.contains(fence))
			fence += "`";
		return fence;
	}

	private static String reason(Exception e) {
		String message = e.getMessage() == null ? e.toString() : e.getMessage();
		return message.contains("HTTP 403") ? message + " The job needs the permission actions: read." : message;
	}

	private static String code(String text) {
		return "<code>" + escape(text) + "</code>";
	}

	/** Escapes HTML, and the characters that Markdown would interpret. */
	private static String escape(String text) {
		StringBuilder escaped = new StringBuilder();
		text.replaceAll("\\s+", " ").codePoints().forEach(c -> {
			if ("&<>\"'`*_[]()|\\#~!@".indexOf(c) >= 0)
				escaped.append("&#").append(c).append(';');
			else
				escaped.appendCodePoint(c);
		});
		return escaped.toString();
	}
}
