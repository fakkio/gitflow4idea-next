package gitflow;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.PlatformTestUtil;
import git4idea.repo.GitRepository;
import git4idea.repo.GitRepositoryImpl;
import gitflow.ui.GitflowTaskPanelTestCase;

import java.io.File;

public class GitflowBranchUtilManagerTest extends GitflowTaskPanelTestCase {

    public void testForgetsTheStateOfADisposedRepository() throws Exception {
        assertNotNull(GitflowBranchUtilManager.getBranchUtil(repo));

        Disposer.dispose(repo);

        assertNull(GitflowBranchUtilManager.getBranchUtil(repositoryAt(virtualFile(root), getProject(), getTestRootDisposable())));
    }

    // The repository that replaced a disposed one at the same path keeps the state it loaded
    public void testKeepsTheStateLoadedSinceForTheSamePath() throws Exception {
        GitRepository replacement = loaded(repositoryAt(virtualFile(root), getProject(), getTestRootDisposable()));

        Disposer.dispose(repo);

        assertNotNull(GitflowBranchUtilManager.getBranchUtil(replacement));
    }

    public void testForgetsTheStateOfAClosedProject() throws Exception {
        File directory = createTempDirectory("gitflow-closed");
        initGitflow(directory);
        Project closed = PlatformTestUtil.loadAndOpenProject(directory.toPath(), getTestRootDisposable());
        GitRepository repository = loaded(repositoryAt(virtualFile(directory), closed, closed));
        assertNotNull(GitflowBranchUtilManager.getBranchUtil(repository));

        PlatformTestUtil.forceCloseProjectWithoutSaving(closed);

        assertNull(GitflowBranchUtilManager.getBranchUtil(repository));
    }

    // Such as a project opened on a repository nested in another project
    public void testKeepsTheStateOfEachProjectApart() throws Exception {
        File directory = createTempDirectory("gitflow-shared");
        initGitflow(directory);
        GitRepository here = loaded(repositoryAt(virtualFile(directory), getProject(), getTestRootDisposable()));
        GitflowBranchUtil loadedHere = GitflowBranchUtilManager.getBranchUtil(here);
        Project other = PlatformTestUtil.loadAndOpenProject(directory.toPath(), getTestRootDisposable());

        GitRepository there = loaded(repositoryAt(virtualFile(directory), other, other));

        assertSame(loadedHere, GitflowBranchUtilManager.getBranchUtil(here));
        assertNotNull(GitflowBranchUtilManager.getBranchUtil(there));
        assertNotSame(loadedHere, GitflowBranchUtilManager.getBranchUtil(there));

        PlatformTestUtil.forceCloseProjectWithoutSaving(other);

        assertSame(loadedHere, GitflowBranchUtilManager.getBranchUtil(here));
    }

    // A repository at the path, not loaded
    private static GitRepository repositoryAt(VirtualFile rootFile, Project project, Disposable parent) throws Exception {
        return onPooledThread(() -> GitRepositoryImpl.createInstance(rootFile, project, parent));
    }

    private static GitRepository loaded(GitRepository repository) throws Exception {
        onPooledThread(() -> {
            GitflowBranchUtilManager.setupBranchUtil(repository.getProject(), repository);
            return null;
        });
        return repository;
    }
}
