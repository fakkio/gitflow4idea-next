package gitflow.ui;

import com.intellij.openapi.vcs.ProjectLevelVcsManager;
import com.intellij.openapi.vfs.VirtualFile;
import git4idea.config.GitVcsSettings;
import git4idea.repo.GitRepository;

import java.io.File;
import java.util.List;

public class CurrentRepositoryTest extends GitflowTaskPanelTestCase {

    private String previousRecentRoot;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        previousRecentRoot = GitVcsSettings.getInstance(getProject()).getRecentRootPath();
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            // The light project outlives the test
            GitVcsSettings.getInstance(getProject()).setRecentRoot(previousRecentRoot == null ? "" : previousRecentRoot);
            ProjectLevelVcsManager.getInstance(getProject()).setDirectoryMappings(List.of());
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    public void testFindsTheOnlyRepositoryWithoutAFile() {
        mapGit(root);

        assertEquals(virtualFile(root), rootOf(CurrentRepository.find(getProject())));
    }

    public void testFindsTheRepositoryOfTheFile() throws Exception {
        File other = otherRepository();
        mapGit(root, other);

        assertEquals(virtualFile(other), rootOf(CurrentRepository.find(getProject(), virtualFile(fileIn(other)))));
    }

    public void testFindsTheNestedRepositoryOfAFileInIt() throws Exception {
        File nested = new File(root, "nested");
        assertTrue(nested.mkdir());
        gitIn(nested, "init", "-q");
        mapGit(root, nested);

        assertEquals(virtualFile(nested), rootOf(CurrentRepository.find(getProject(), virtualFile(fileIn(nested)))));
        assertEquals(virtualFile(root), rootOf(CurrentRepository.find(getProject(), virtualFile(fileIn(root)))));
    }

    public void testFindsNoRepositoryInAProjectWithoutOne() throws Exception {
        assertNull(CurrentRepository.find(getProject(), virtualFile(fileIn(root))));
    }

    // Git remembers the root of the last operation
    public void testFindsTheRecentRepositoryForAFileOutsideTheRepositories() throws Exception {
        File other = otherRepository();
        mapGit(root, other);
        File outside = createTempDirectory("outside");
        GitVcsSettings.getInstance(getProject()).setRecentRoot(virtualFile(other).getPath());

        assertEquals(virtualFile(other), rootOf(CurrentRepository.find(getProject(), virtualFile(fileIn(outside)), null)));
    }

    private File otherRepository() throws Exception {
        File other = createTempDirectory("gitflow-other");
        gitIn(other, "init", "-q");
        return other;
    }

    private static VirtualFile rootOf(GitRepository repository) {
        assertNotNull(repository);
        return repository.getRoot();
    }
}
