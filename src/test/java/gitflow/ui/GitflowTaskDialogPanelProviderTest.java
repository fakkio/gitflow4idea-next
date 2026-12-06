package gitflow.ui;

import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vcs.ProjectLevelVcsManager;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.tasks.LocalTask;
import com.intellij.tasks.impl.LocalTaskImpl;
import gitflow.GitflowBranchUtilManager;

import java.io.File;
import java.util.List;

public class GitflowTaskDialogPanelProviderTest extends GitflowTaskPanelTestCase {

    private final GitflowTaskDialogPanelProvider provider = new GitflowTaskDialogPanelProvider();
    private final LocalTask task = new LocalTaskImpl("LOCAL-00001", "Some task");

    @Override
    protected void tearDown() throws Exception {
        try {
            FileEditorManager editors = FileEditorManager.getInstance(getProject());
            for (VirtualFile open : editors.getOpenFiles()) {
                editors.closeFile(open);
            }
            // The light project outlives the test
            ProjectLevelVcsManager.getInstance(getProject()).setDirectoryMappings(List.of());
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    // The repository of the test case is mapped to no directory of the project
    public void testOffersNoPanelInAProjectWithoutGit() {
        assertNull(provider.getOpenTaskPanel(getProject(), task));
        assertNull(provider.getCloseTaskPanel(getProject(), task));
    }

    public void testStartsTheFeatureInTheRepositoryOfTheFileInTheEditor() throws Exception {
        File other = FileUtil.createTempDirectory("gitflow-other", null);
        Disposer.register(getTestRootDisposable(), () -> FileUtil.delete(other));
        initGitflow(other);
        mapGit(root, other);
        onPooledThread(() -> {
            GitflowBranchUtilManager.update(getProject());
            return null;
        });

        assertEquals(file(other), rootOfTheFeatureStartedWithAFileOpenIn(other));
        assertEquals(file(root), rootOfTheFeatureStartedWithAFileOpenIn(root));
    }

    private VirtualFile rootOfTheFeatureStartedWithAFileOpenIn(File repository) throws Exception {
        File source = new File(repository, "src/Main.java");
        FileUtil.writeToFile(source, "class Main {}");
        FileEditorManager.getInstance(getProject()).openFile(file(source), true);
        gitflowRepositories.clear();

        GitflowOpenTaskPanel panel = (GitflowOpenTaskPanel) provider.getOpenTaskPanel(getProject(), task);
        assertNotNull(panel);
        startFeature(panel, "one");

        assertEquals(1, gitflowRepositories.size());
        return gitflowRepositories.get(0).getRoot();
    }

    private static VirtualFile file(File file) {
        VirtualFile found = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(file);
        assertNotNull(file.getPath(), found);
        return found;
    }
}
