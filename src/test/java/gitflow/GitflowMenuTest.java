package gitflow;

import com.intellij.dvcs.ui.BranchActionGroup;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.impl.SimpleDataContext;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vcs.ProjectLevelVcsManager;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.testFramework.TestActionEvent;
import gitflow.ui.GitflowTaskPanelTestCase;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class GitflowMenuTest extends GitflowTaskPanelTestCase {

    private File otherRoot;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        otherRoot = FileUtil.createTempDirectory("other", null);
        gitIn(otherRoot, "init", "-q");
        gitIn(otherRoot, "-c", "user.name=test", "-c", "user.email=test@example.com",
                "commit", "-q", "--allow-empty", "--no-gpg-sign", "-m", "initial");
        mapGit(root, otherRoot);
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            ProjectLevelVcsManager.getInstance(getProject()).setDirectoryMappings(List.of());
            FileUtil.delete(otherRoot);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    public void testMarksTheRepositoryOfTheCurrentFileEachTimeTheMenuIsOpened() {
        assertEquals(List.of(otherRoot.getName()), favoritesWhenOpenedFrom(otherRoot));
        assertEquals(List.of(root.getName()), favoritesWhenOpenedFrom(root));
    }

    private List<String> favoritesWhenOpenedFrom(File file) {
        DataContext dataContext = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.VIRTUAL_FILE, LocalFileSystem.getInstance().refreshAndFindFileByIoFile(file))
                .build();
        GitflowMenu menu = new GitflowMenu();
        List<String> favorites = new ArrayList<>();
        for (AnAction child : menu.getChildren(TestActionEvent.createTestEvent(menu, dataContext))) {
            if (child instanceof BranchActionGroup group && group.isFavorite()) {
                favorites.add(group.getTemplatePresentation().getText());
            }
        }
        return favorites;
    }
}
