package gitflow;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import git4idea.GitUtil;
import git4idea.repo.GitRepository;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The gitflow state of each repository of a project, loaded in the background and read from the EDT.
 * <p>
 * Each project keeps its own, as two open projects can hold a repository at the same path, and it goes
 * away with the project. The state of a repository is dropped when the repository is disposed.
 */
public final class GitflowBranchUtilManager {

    // By repository path
    private final Map<String, GitflowBranchUtil> branchUtils = new ConcurrentHashMap<>();
    // The repositories whose disposal already drops their state
    private final Set<GitRepository> dropOnDisposal = ConcurrentHashMap.newKeySet();

    @Nullable
    private static GitflowBranchUtilManager forProject(@NotNull Project project) {
        return project.isDisposed() ? null : project.getService(GitflowBranchUtilManager.class);
    }

    /**
     * @return the gitflow state loaded for the repository in its own project, or null if none is loaded yet
     */
    @Nullable
    static public GitflowBranchUtil getBranchUtil(@Nullable GitRepository repo){
        if (repo == null) {
            return null;
        }
        GitflowBranchUtilManager manager = forProject(repo.getProject());
        return manager == null ? null : manager.branchUtils.get(repo.getPresentableUrl());
    }

    /**
     * Loads the gitflow state of the repository into the project's cache.
     * Runs git, so it must be called from a background thread, never the EDT.
     */
    static public void setupBranchUtil(@NotNull Project project, @NotNull GitRepository repo){
        GitflowBranchUtilManager manager = forProject(project);
        if (manager != null) {
            manager.put(repo, new GitflowBranchUtil(project, repo));
        }
    }

    /**
     * Repopulates the branchUtils for each repo.
     * Runs git, so it must be called from a background thread, never the EDT.
     * @param proj
     */
    static public void update(Project proj){
        List<GitRepository> gitRepositories = GitUtil.getRepositoryManager(proj).getRepositories();
        for (GitRepository repo : gitRepositories) {
            GitflowBranchUtilManager.setupBranchUtil(proj, repo);
        }
    }

    private void put(@NotNull GitRepository repo, @NotNull GitflowBranchUtil branchUtil) {
        branchUtils.put(repo.getPresentableUrl(), branchUtil);
        // Once per repository, not at each refresh. A repository disposed while git ran gets no state.
        if (dropOnDisposal.add(repo) && !Disposer.tryRegister(repo, () -> drop(repo))) {
            drop(repo);
        }
    }

    // Leaves the state that another repository at the same path loaded since
    private void drop(@NotNull GitRepository repo) {
        dropOnDisposal.remove(repo);
        branchUtils.computeIfPresent(repo.getPresentableUrl(),
                (path, branchUtil) -> branchUtil.myRepo == repo ? null : branchUtil);
    }
}
