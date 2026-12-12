package gitflow;

import git4idea.commands.GitCommandResult;
import gitflow.ui.GitflowTaskPanelTestCase;

import java.io.File;

/**
 * Runs the real git-flow commands against a real repository. git-flow itself need not be installed: the tests stop
 * before calling it.
 */
public class GitflowImplTest extends GitflowTaskPanelTestCase {

    // The production branch is created before the development branch fails, so git flow init never runs
    public void testInitCreatesTheBaseBranchesOnlyOnOriginBeforeTheFirstThatFails() throws Exception {
        File origin = createTempDirectory("gitflow-origin");
        initGitflow(origin);
        gitIn(origin, "branch", "production");
        git("remote", "add", "origin", origin.getPath());
        git("fetch", "-q", "origin");
        updateRepo();

        GitflowInitOptions options = new GitflowInitOptions();
        options.setProductionBranch("production");
        options.setProductionBranchOnlyOnOrigin(true);
        options.setDevelopmentBranch("missing");
        options.setDevelopmentBranchOnlyOnOrigin(true);

        GitCommandResult result = onPooledThread(() -> new GitflowImpl().initRepo(repo, options));

        assertFalse(result.getErrorOutputAsJoinedString(), result.success());
        // Fails unless the production branch now exists locally
        git("rev-parse", "--verify", "-q", "refs/heads/production");
    }
}
