package gitflow.ui;

import com.intellij.notification.Notification;
import com.intellij.notification.NotificationType;
import com.intellij.notification.Notifications;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.ui.TestDialog;
import com.intellij.openapi.ui.TestDialogManager;
import com.intellij.openapi.ui.popup.JBPopup;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vcs.ProjectLevelVcsManager;
import com.intellij.testFramework.PlatformTestUtil;
import gitflow.GitflowBranchUtilManager;
import gitflow.GitflowVersionTester;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class GitflowWidgetTest extends GitflowTaskPanelTestCase {

    private final List<String> dialogs = new ArrayList<>();
    private final List<JBPopup> popups = new ArrayList<>();
    private final List<Notification> notifications = new ArrayList<>();
    private TestDialog previousDialog;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        previousDialog = TestDialogManager.setTestDialog(message -> {
            dialogs.add(message);
            return Messages.NO;
        });
        getProject().getMessageBus().connect(getTestRootDisposable())
                .subscribe(Notifications.TOPIC, new Notifications() {
                    @Override
                    public void notify(@NotNull Notification notification) {
                        notifications.add(notification);
                    }
                });
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            TestDialogManager.setTestDialog(previousDialog);
            FileEditorManagerEx.getInstanceEx(getProject()).closeAllFiles();
            ProjectLevelVcsManager.getInstance(getProject()).setDirectoryMappings(List.of());
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    public void testShowsTheNotFoundDialogInsteadOfThePopupWhenGitflowIsMissing() {
        mapGit(root);
        gitflowIsMissing();
        GitflowVersionTester.forProject(getProject()).init();

        widget().showPopup(popups::add);

        assertEquals(1, dialogs.size());
        assertTrue(dialogs.get(0), dialogs.get(0).contains("The Git Flow CLI was not found."));
        assertTrue(dialogs.get(0), dialogs.get(0).contains("git-flow-next"));
        assertEmpty(popups);
    }

    public void testShowsTheUnsupportedVersionDialogInsteadOfThePopupForAnUnsupportedGitflow() {
        mapGit(root);
        gitflowVersionIs("0.4.1");
        GitflowVersionTester.forProject(getProject()).init();

        widget().showPopup(popups::add);

        assertEquals(1, dialogs.size());
        assertTrue(dialogs.get(0), dialogs.get(0).contains("The Git Flow CLI version installed isn't supported."));
        assertEmpty(popups);
    }

    public void testWarnsThatTheProjectHasNoGitRepository() {
        widget().showPopup(popups::add);
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue();

        assertEquals(1, notifications.size());
        assertEquals(NotificationType.WARNING, notifications.get(0).getType());
        assertTrue(notifications.get(0).getContent(), notifications.get(0).getContent().contains("no Git repository"));
        assertEmpty(dialogs);
        assertEmpty(popups);
    }

    public void testSaysGitflowIsNotFoundOnceTheCheckFails() {
        gitflowIsMissing();
        GitflowVersionTester.forProject(getProject()).init();

        assertEquals("Git Flow Not Found", widget().getSelectedValue());
    }

    // git-flow installed while the IDE is open
    public void testStopsSayingGitflowIsNotFoundOnceAVersionIsRead() {
        GitflowVersionTester tester = GitflowVersionTester.forProject(getProject());
        gitflowIsMissing();
        tester.init();
        gitflowVersionIs("1.12.3 (AVH Edition)");
        tester.init();

        assertDoesntContain(List.of("Git Flow Not Found", "Unsupported Git Flow Version"), widget().getSelectedValue());
    }

    // The NVIE original prints only its version number
    public void testSaysTheVersionIsUnsupportedForAnUnsupportedGitflow() {
        gitflowVersionIs("0.4.1");
        GitflowVersionTester.forProject(getProject()).init();

        assertEquals("Unsupported Git Flow Version", widget().getSelectedValue());
    }

    public void testNamesTheRepositoryOfTheSelectedEditorInTheTooltip() throws Exception {
        File other = createTempDirectory("gitflow-other");
        initGitflow(other);
        mapGit(root, other);
        gitflowVersionIs("1.12.3 (AVH Edition)");
        GitflowVersionTester.forProject(getProject()).init();
        onPooledThread(() -> {
            GitflowBranchUtilManager.update(getProject());
            return null;
        });
        GitflowWidget widget = widget();

        select(fileIn(other));
        assertTrue(widget.getTooltipText(), widget.getTooltipText().endsWith("Root: " + other.getName()));

        select(fileIn(root));
        assertTrue(widget.getTooltipText(), widget.getTooltipText().endsWith("Root: " + root.getName()));
    }

    // The status bar can redraw the widget once more after its project is closed
    public void testShowsNothingOnceItsProjectIsClosed() throws Exception {
        File directory = createTempDirectory("gitflow-closed");
        Project closed = PlatformTestUtil.loadAndOpenProject(directory.toPath(), getTestRootDisposable());
        GitflowWidget widget = widget(closed);

        PlatformTestUtil.forceCloseProjectWithoutSaving(closed);

        assertEquals("", widget.getText());
        assertEquals("", widget.getTooltipText());
    }

    private void select(File file) {
        FileEditorManager.getInstance(getProject()).openFile(virtualFile(file), true);
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue();
    }

    private GitflowWidget widget() {
        return widget(getProject());
    }

    private GitflowWidget widget(Project project) {
        GitflowWidget widget = new GitflowWidget(project);
        Disposer.register(getTestRootDisposable(), widget);
        return widget;
    }
}
