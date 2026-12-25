package org.github.cidiff;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Finds the logs of the <code>cidiff gh</code> command. Downloads the log of a failed GitHub Actions job, and the log of the same job in
 * the last run that passed before it.
 */
public final class GitHubLogs {

	private static final Pattern REPOSITORY = Pattern.compile("[\\w.-]+/[\\w.-]+");
	private static final Pattern RUN_URL = Pattern.compile(
			"https://github\\.com/([\\w.-]+/[\\w.-]+)/actions/runs/(\\d+)(?:/attempts/(\\d+))?(?:/job/(\\d+))?/?(?:[?#].*)?");

	private static final String RUN_FIELDS = "[.id, .workflow_id, .created_at, .head_branch, .html_url] | @tsv";
	private static final String JOB_FIELDS = ".jobs[] | [.id, .conclusion, .name] | @tsv";

	private final Gh gh;

	GitHubLogs(Gh gh) {
		this.gh = gh;
	}

	/**
	 * Runs the GitHub command line tool.
	 */
	interface Gh {

		/**
		 * @param output the file that receives the standard output
		 * @throws Failure if the command fails, with its error message
		 */
		void run(Path output, List<String> args) throws IOException;

	}

	/**
	 * A problem to report to the user, without a stack trace.
	 */
	static final class Failure extends RuntimeException {

		Failure(String message) {
			super(message);
		}

	}

	/**
	 * @param repository null for the repository of the current directory
	 * @param run        null for the latest failed run, on the current branch first when there is no repository
	 * @param attempt    null for the latest attempt
	 * @param jobId      null when the URL does not contain a job
	 * @param jobName    null for the first failed job
	 */
	record Request(String repository, String run, String attempt, String jobId, String jobName) {

		/**
		 * @param target  the repository or the URL of a run, or null
		 * @param jobName the name of a job, or null
		 */
		static Request parse(String target, String jobName) {
			if (target == null)
				return new Request(null, null, null, null, jobName);
			Matcher url = RUN_URL.matcher(target);
			if (url.matches())
				return new Request(url.group(1), url.group(2), url.group(3), jobName == null ? url.group(4) : null, jobName);
			if (REPOSITORY.matcher(target).matches())
				return new Request(target, null, null, null, jobName);
			throw new Failure("Expected OWNER/REPO or the URL of a GitHub Actions run, got: " + target);
		}

	}

	record Run(String id, String workflow, String createdAt, String branch, String url) {}

	record Job(String id, String conclusion, String name) {

		boolean failed() {
			return conclusion.equals("failure") || conclusion.equals("timed_out");
		}

	}

	/** The runs that were compared. */
	record Runs(Run passed, Run failed) {}

	/** Lists the failed jobs of the run of a request. */
	List<Job> failedJobs(Request request) throws IOException {
		return jobs("repos/" + request.repository() + "/actions/runs/" + request.run() + "/jobs").stream().filter(Job::failed).toList();
	}

	Runs download(Request request, Path passLog, Path failLog) throws IOException {
		List<String> view = new ArrayList<>(List.of("repo", "view"));
		if (request.repository() != null)
			view.add(request.repository());
		view.addAll(List.of("--json", "nameWithOwner,defaultBranchRef", "--jq", "[.nameWithOwner, .defaultBranchRef.name] | @tsv"));
		String[] repository = query(view).getFirst();
		String actions = "repos/" + repository[0] + "/actions/";

		Run failedRun = failedRun(actions, request);
		Job failedJob = failedJob(actions, failedRun, request);
		Run passedRun = passedRun(actions, failedRun, repository[1]);
		Job passedJob = jobs(actions + "runs/" + passedRun.id() + "/jobs").stream()
				.filter(job -> job.name().equals(failedJob.name()) && job.conclusion().equals("success"))
				.findFirst()
				.orElseThrow(() -> new Failure("The job \"" + failedJob.name() + "\" did not run in the last run that passed: " + passedRun.url()));

		// on the error stream, to keep the standard output for the report
		System.err.println("Job:    " + failedJob.name());
		System.err.println("Passed: " + passedRun.url() + " (" + passedRun.branch() + ", " + passedRun.createdAt() + ")");
		System.err.println("Failed: " + failedRun.url() + " (" + failedRun.branch() + ", " + failedRun.createdAt() + ")");
		downloadLog(actions, passedJob, passedRun, passLog);
		downloadLog(actions, failedJob, failedRun, failLog);
		return new Runs(passedRun, failedRun);
	}

	private Run failedRun(String actions, Request request) throws IOException {
		if (request.run() != null)
			return runs(actions + "runs/" + request.run(), RUN_FIELDS).getFirst();
		// the "dynamic" runs are started by GitHub itself, for example for Dependabot
		String filter = ".workflow_runs[] | select(.event != \"dynamic\") | " + RUN_FIELDS;
		if (request.repository() == null) {
			List<Run> runs = List.of();
			try {
				// gh replaces {branch} with the current branch, only in the parameters given with -F
				runs = toRuns(query(List.of("api", actions + "runs", "--method", "GET", "--jq", filter,
						"-f", "status=failure", "-f", "per_page=50", "-F", "branch={branch}")));
			} catch (Failure e) {
				// no current branch (detached HEAD). Any other problem also makes the next request fail.
			}
			if (!runs.isEmpty())
				return runs.getFirst();
			System.err.println("No failed run on the current branch, looking at all the branches.");
		}
		List<Run> runs = runs(actions + "runs", filter, "status=failure", "per_page=50");
		if (runs.isEmpty())
			throw new Failure("No failed run found. Give the URL of a run to choose it.");
		return runs.getFirst();
	}

	private Job failedJob(String actions, Run run, Request request) throws IOException {
		String path = actions + "runs/" + run.id() + (request.attempt() == null ? "" : "/attempts/" + request.attempt()) + "/jobs";
		// the job of a URL can belong to an older attempt
		List<Job> jobs = request.jobId() != null && request.attempt() == null ? jobs(path, "filter=all") : jobs(path);
		List<Job> failed = jobs.stream().filter(Job::failed).toList();
		if (failed.isEmpty())
			throw new Failure("No failed job in " + run.url());
		String names = failed.stream().map(job -> "\n  " + job.name()).distinct().collect(Collectors.joining());
		if (request.jobId() != null || request.jobName() != null) {
			return failed.stream()
					.filter(job -> request.jobId() != null ? job.id().equals(request.jobId()) : job.name().equals(request.jobName()))
					.findFirst()
					.orElseThrow(() -> new Failure("This job did not fail in " + run.url() + "\nFailed jobs:" + names));
		}
		if (failed.size() > 1)
			System.err.println("Several jobs failed, showing the first one. Choose another one with --job NAME:" + names);
		return failed.getFirst();
	}

	private Run passedRun(String actions, Run failed, String defaultBranch) throws IOException {
		for (String branch : List.of(failed.branch(), defaultBranch)) {
			List<Run> runs = runs(actions + "workflows/" + failed.workflow() + "/runs", ".workflow_runs[] | " + RUN_FIELDS,
					"status=success", "branch=" + branch, "created=<" + failed.createdAt(), "per_page=1");
			if (!runs.isEmpty())
				return runs.getFirst();
		}
		throw new Failure("No run of this workflow passed before " + failed.url());
	}

	private void downloadLog(String actions, Job job, Run run, Path log) throws IOException {
		String path = actions + "jobs/" + job.id() + "/logs";
		try {
			try {
				// the logs contain colors, that recent versions of gh refuse to print without this flag
				gh.run(log, List.of("api", path, "--allow-escape-sequences"));
			} catch (Failure e) {
				if (!e.getMessage().contains("unknown flag"))
					throw e;
				gh.run(log, List.of("api", path));
			}
		} catch (Failure e) {
			boolean missing = e.getMessage().contains("HTTP 410") || e.getMessage().contains("HTTP 404");
			throw new Failure("Cannot download the log of " + run.url() + "\n" + e.getMessage()
					+ (missing ? "\nGitHub deletes the logs after a while, 90 days by default." : ""));
		}
	}

	private List<Run> runs(String path, String filter, String... parameters) throws IOException {
		return toRuns(api(path, filter, false, parameters));
	}

	private static List<Run> toRuns(List<String[]> lines) {
		return lines.stream().map(f -> new Run(f[0], f[1], f[2], f[3], f[4])).toList();
	}

	private List<Job> jobs(String path, String... parameters) throws IOException {
		return api(path, JOB_FIELDS, true, parameters).stream().map(f -> new Job(f[0], f[1], f[2])).toList();
	}

	private List<String[]> api(String path, String filter, boolean allPages, String... parameters) throws IOException {
		List<String> args = new ArrayList<>(List.of("api", path, "--method", "GET", "--jq", filter));
		if (allPages)
			args.addAll(List.of("--paginate", "-f", "per_page=100"));
		for (String parameter : parameters)
			args.addAll(List.of("-f", parameter));
		return query(args);
	}

	/**
	 * Runs a command that prints lines of values separated by tabs.
	 */
	private List<String[]> query(List<String> args) throws IOException {
		Path output = Files.createTempFile("cidiff", ".tsv");
		try {
			gh.run(output, args);
			return Files.readAllLines(output).stream().map(line -> line.split("\t", -1)).toList();
		} finally {
			Files.delete(output);
		}
	}

	static void runGh(Path output, List<String> args) throws IOException {
		List<String> command = new ArrayList<>(List.of("gh"));
		command.addAll(args);
		Process process;
		try {
			process = new ProcessBuilder(command).redirectOutput(output.toFile()).start();
		} catch (IOException e) {
			throw new Failure("Cannot run gh, the GitHub command line tool. Install it from https://cli.github.com");
		}
		process.getOutputStream().close();
		String error = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8).strip();
		try {
			if (process.waitFor() != 0)
				throw new Failure(error);
		} catch (InterruptedException e) {
			process.destroy();
			Thread.currentThread().interrupt();
			throw new Failure("Interrupted");
		}
	}

}
