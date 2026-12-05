package gitflow;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.progress.ProcessCanceledException;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.VcsException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Checks which {@code git-flow} the project runs. The check has three outcomes: not run yet,
 * git-flow missing (the {@code git flow version} command failed), and a version read.
 */
public final class GitflowVersionTester {

	private static final Logger logger = Logger.getInstance(GitflowVersionTester.class);

	public static GitflowVersionTester forProject(@NotNull Project project) {
		return project.getService(GitflowVersionTester.class);
	}

	@NotNull private final Project project;

	private volatile String version = null;
	private volatile boolean missing = false;

	public GitflowVersionTester(@NotNull Project project) {
		this.project = project;
	}

	/**
	 * Returns the installed {@code git-flow} version, as the output of the last
	 * {@code git flow version} command that succeeded.
	 *
	 * @return the {@code git flow} version, or {@code null} if none has been read
	 */
	@Nullable
	public String getVersion() {
		return version;
	}

	/**
	 * Returns true if the {@code git flow} version can be determined
	 * and is a supported implementation: AVH Edition, git-flow-next,
	 * or gitflow-cjs. The unmaintained NVIE original version is not supported.
	 *
	 * @return true if the installed git flow CLI is a supported version.
	 */
	public boolean isSupportedVersion() {
		String version = this.version;
		if (version == null) {
			return false;
		}

		String normalized = version.toLowerCase(Locale.ROOT);
		// Support: AVH Edition, git-flow-next, gitflow-cjs
		return normalized.contains("avh")
			|| normalized.contains("git-flow-next")
			|| normalized.contains("git flow next")
			|| normalized.contains("cjs");
	}

	/**
	 * Runs {@code git flow version}. Runs git: never call it on the EDT.
	 */
	public void init(){
		Gitflow gitflow = ApplicationManager.getApplication().getService(Gitflow.class);
		try {
			String returnedVersion = gitflow.version(project).getOutputOrThrow();
			logger.info("git flow version: " + returnedVersion);
			missing = false;
			version = returnedVersion;
		} catch (VcsException e) {
			// An expected condition when git-flow is not installed: not an IDE internal error
			logger.info("git flow version failed, git-flow is missing: " + e.getMessage());
			version = null;
			missing = true;
		} catch (ProcessCanceledException e) {
			throw e;
		} catch (RuntimeException e) {
			// Left as not run: the next repository change checks again, so warn instead of an internal error
			logger.warn("Could not run git flow version", e);
		}
	}

	/**
	 * Returns true if the last check could not run git-flow.
	 */
	public boolean isMissing() {
		return missing;
	}

	public boolean hasVersionBeenTested(){
		return version != null;
	}
}
