package gitflow;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Computable;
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
 * The {@link GitflowBranchUtil} of each repository of a project, loaded in the background and read from the EDT.
 * <p>
 * Each project keeps its own, as two open projects can hold a repository at the same path, and they go
 * away with the project. The one of a repository is dropped when the repository is disposed.
 */
public final class GitflowBranchUtilManager {

    // By repository path
    private final Map<String, GitflowBranchUtil> branchUtils = new ConcurrentHashMap<>();
    // The repositories whose disposal already drops their branch util
    private final Set<GitRepository> registeredForDisposal = ConcurrentHashMap.newKeySet();

    // Call it in a read action: the project is not disposed while one runs, so the service can still be created
    @Nullable
    private static GitflowBranchUtilManager forProject(@NotNull Project project) {
        return project.isDisposed() ? null : project.getService(GitflowBranchUtilManager.class);
    }

    /**
     * @return the branch util loaded for the repository in its own project, or null if none is loaded yet
     */
    @Nullable
    static public GitflowBranchUtil getBranchUtil(@Nullable GitRepository repo){
        if (repo == null) {
            return null;
        }
        return ApplicationManager.getApplication().runReadAction((Computable<GitflowBranchUtil>) () -> {
            GitflowBranchUtilManager manager = forProject(repo.getProject());
            return manager == null ? null : manager.branchUtils.get(repo.getPresentableUrl());
        });
    }

    /**
     * Loads the branch util of the repository into the project's cache.
     * Runs git, so it must be called from a background thread, never the EDT.
     */
    static public void setupBranchUtil(@NotNull Project project, @NotNull GitRepository repo){
        // Outside the read action: it runs git
        GitflowBranchUtil branchUtil = new GitflowBranchUtil(project, repo);
        ApplicationManager.getApplication().runReadAction(() -> {
            GitflowBranchUtilManager manager = forProject(project);
            if (manager != null) {
                manager.put(repo, branchUtil);
            }
        });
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
        if (registeredForDisposal.add(repo) && !Disposer.tryRegister(repo, () -> drop(repo))) {
            drop(repo);
        }
    }

    // Leaves the state that another repository at the same path loaded since
    private void drop(@NotNull GitRepository repo) {
        registeredForDisposal.remove(repo);
        branchUtils.computeIfPresent(repo.getPresentableUrl(),
                (path, branchUtil) -> branchUtil.myRepo == repo ? null : branchUtil);
    }
}
