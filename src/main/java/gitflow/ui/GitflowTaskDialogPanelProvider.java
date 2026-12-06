package gitflow.ui;

import com.intellij.openapi.project.Project;
import com.intellij.tasks.LocalTask;
import com.intellij.tasks.TaskManager;
import com.intellij.tasks.actions.vcs.VcsTaskDialogPanelProvider;
import com.intellij.tasks.ui.TaskDialogPanel;
import git4idea.repo.GitRepository;
import gitflow.GitflowBranchUtil;
import gitflow.GitflowBranchUtilManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


public class GitflowTaskDialogPanelProvider extends VcsTaskDialogPanelProvider {

    @Nullable
    @Override
    public TaskDialogPanel getOpenTaskPanel(@NotNull Project project, @NotNull LocalTask task) {
        GitRepository currentRepo = gitflowRepository(project);
        return currentRepo != null && TaskManager.getManager(project).isVcsEnabled()
                ? new GitflowOpenTaskPanel(project, task, currentRepo) : null;
    }

    @Nullable
    @Override
    public TaskDialogPanel getCloseTaskPanel(@NotNull Project project, @NotNull LocalTask task) {
        GitRepository currentRepo = gitflowRepository(project);
        return currentRepo != null && TaskManager.getManager(project).isVcsEnabled()
                ? new GitflowCloseTaskPanel(project, task, currentRepo) : null;
    }

    /**
     * @return the repository of the file in the editor, or the one Git falls back to, when it is set up for
     * git-flow; else null. The dialogs ask on the EDT, so the lookup must not be a slow operation.
     */
    @Nullable
    private static GitRepository gitflowRepository(@NotNull Project project) {
        GitRepository repo = CurrentRepository.ofSelectedEditor(project);
        GitflowBranchUtil branchUtil = GitflowBranchUtilManager.getBranchUtil(repo);
        return branchUtil != null && branchUtil.hasGitflow() ? repo : null;
    }
}
