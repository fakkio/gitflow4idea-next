package gitflow.ui;

import com.intellij.openapi.fileEditor.FileEditor;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.vfs.VirtualFile;
import git4idea.config.GitVcsSettings;
import git4idea.repo.GitRepository;
import git4idea.repo.GitRepositoryManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds the Git repository the user is working in, cheaply enough for the EDT.
 * <p>
 * {@code GitBranchUtil}'s lookups ask the VCS manager for the root of a file, which older IDEs (build 242)
 * report as a slow operation on the EDT. This one matches the file against the roots of the repositories
 * Git already knows about, going up through its parents in the VFS.
 */
final class CurrentRepository {

    private CurrentRepository() {
    }

    /**
     * @return the repository of the file in the selected editor, as {@link #find} does
     */
    @Nullable
    static GitRepository ofSelectedEditor(@NotNull Project project) {
        FileEditor editor = FileEditorManager.getInstance(project).getSelectedEditor();
        return find(project, editor == null ? null : editor.getFile());
    }

    /**
     * @param files the files the user points at, most relevant first; nulls are skipped
     * @return the deepest repository holding the first file that is in one; else the repository of the last
     * Git operation; else the one holding the project directory; else any; null when the project has none
     */
    @Nullable
    static GitRepository find(@NotNull Project project, @Nullable VirtualFile... files) {
        List<GitRepository> repositories = GitRepositoryManager.getInstance(project).getRepositories();
        if (repositories.isEmpty()) {
            return null;
        }

        Map<VirtualFile, GitRepository> byRoot = new HashMap<>();
        for (GitRepository repository : repositories) {
            byRoot.put(repository.getRoot(), repository);
        }
        for (VirtualFile file : files) {
            GitRepository repository = holding(file, byRoot);
            if (repository != null) {
                return repository;
            }
        }

        String recentRoot = GitVcsSettings.getInstance(project).getRecentRootPath();
        for (GitRepository repository : repositories) {
            if (repository.getRoot().getPath().equals(recentRoot)) {
                return repository;
            }
        }
        // The repository of the project itself, rather than one nested in it or beside it
        GitRepository projectRepository = holding(ProjectUtil.guessProjectDir(project), byRoot);
        return projectRepository != null ? projectRepository : repositories.get(0);
    }

    // Going up from the file, the first root met is the deepest one
    @Nullable
    private static GitRepository holding(@Nullable VirtualFile file, @NotNull Map<VirtualFile, GitRepository> byRoot) {
        for (VirtualFile parent = file; parent != null; parent = parent.getParent()) {
            GitRepository repository = byRoot.get(parent);
            if (repository != null) {
                return repository;
            }
        }
        return null;
    }
}
