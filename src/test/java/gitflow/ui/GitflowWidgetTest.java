package gitflow.ui;

import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.ui.TestDialog;
import com.intellij.openapi.ui.TestDialogManager;
import com.intellij.openapi.ui.popup.JBPopup;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vcs.ProjectLevelVcsManager;
import com.intellij.openapi.vcs.VcsDirectoryMapping;
import com.intellij.testFramework.PlatformTestUtil;
import git4idea.GitVcs;
import git4idea.repo.GitRepositoryManager;

import java.util.ArrayList;
import java.util.List;

public class GitflowWidgetTest extends GitflowTaskPanelTestCase {

    private final List<String> dialogs = new ArrayList<>();
    private final List<JBPopup> popups = new ArrayList<>();
    private TestDialog previousDialog;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        previousDialog = TestDialogManager.setTestDialog(message -> {
            dialogs.add(message);
            return Messages.NO;
        });
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            TestDialogManager.setTestDialog(previousDialog);
            ProjectLevelVcsManager.getInstance(getProject()).setDirectoryMappings(List.of());
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    // No git-flow version has been read in the test project, as when git-flow is missing
    public void testShowsTheUnsupportedVersionDialogInsteadOfThePopup() {
        mapGit();

        widget().showPopup(popups::add);

        assertEquals(1, dialogs.size());
        assertTrue(dialogs.get(0), dialogs.get(0).contains("The Git Flow CLI version installed isn't supported."));
        assertEmpty(popups);
    }

    public void testOpensNothingWithoutAGitRepository() {
        widget().showPopup(popups::add);

        assertEmpty(dialogs);
        assertEmpty(popups);
    }

    private GitflowWidget widget() {
        GitflowWidget widget = new GitflowWidget(getProject());
        Disposer.register(getTestRootDisposable(), widget);
        return widget;
    }

    // The widget takes the repository of the project, so git must be mapped in it
    private void mapGit() {
        ProjectLevelVcsManager.getInstance(getProject())
                .setDirectoryMappings(List.of(new VcsDirectoryMapping(root.getPath(), GitVcs.NAME)));
        // The mapping is applied in the background
        PlatformTestUtil.waitWithEventsDispatching("Git is not mapped",
                () -> !GitRepositoryManager.getInstance(getProject()).getRepositories().isEmpty(), 30);
    }
}
