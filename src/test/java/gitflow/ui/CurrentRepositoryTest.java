package gitflow.ui;

import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vcs.ProjectLevelVcsManager;
import com.intellij.openapi.vfs.LocalFileSystem;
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

        assertEquals(file(root), rootOf(CurrentRepository.find(getProject())));
    }

    public void testFindsTheRepositoryOfTheFile() throws Exception {
        File other = otherRepository();
        mapGit(root, other);

        assertEquals(file(other), rootOf(CurrentRepository.find(getProject(), file(fileIn(other)))));
    }

    public void testFindsTheNestedRepositoryOfAFileInIt() throws Exception {
        File nested = new File(root, "nested");
        assertTrue(nested.mkdir());
        gitIn(nested, "init", "-q");
        mapGit(root, nested);

        assertEquals(file(nested), rootOf(CurrentRepository.find(getProject(), file(fileIn(nested)))));
        assertEquals(file(root), rootOf(CurrentRepository.find(getProject(), file(fileIn(root)))));
    }

    public void testFindsNoRepositoryInAProjectWithoutOne() throws Exception {
        assertNull(CurrentRepository.find(getProject(), file(fileIn(root))));
    }

    // Git remembers the root of the last operation
    public void testFindsTheRecentRepositoryForAFileOutsideTheRepositories() throws Exception {
        File other = otherRepository();
        mapGit(root, other);
        File outside = FileUtil.createTempDirectory("outside", null);
        Disposer.register(getTestRootDisposable(), () -> FileUtil.delete(outside));
        GitVcsSettings.getInstance(getProject()).setRecentRoot(file(other).getPath());

        assertEquals(file(other), rootOf(CurrentRepository.find(getProject(), file(fileIn(outside)), null)));
    }

    private File otherRepository() throws Exception {
        File other = FileUtil.createTempDirectory("gitflow-other", null);
        Disposer.register(getTestRootDisposable(), () -> FileUtil.delete(other));
        gitIn(other, "init", "-q");
        return other;
    }

    private static File fileIn(File directory) throws Exception {
        File file = new File(directory, "src/Main.java");
        FileUtil.writeToFile(file, "class Main {}");
        return file;
    }

    private static VirtualFile file(File file) {
        VirtualFile found = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(file);
        assertNotNull(file.getPath(), found);
        return found;
    }

    private static VirtualFile rootOf(GitRepository repository) {
        assertNotNull(repository);
        return repository.getRoot();
    }
}
