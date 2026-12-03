package gitflow.ui;

import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.tasks.LocalTask;
import com.intellij.tasks.impl.LocalTaskImpl;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.util.ui.UIUtil;
import git4idea.commands.GitCommandResult;
import gitflow.GitflowProjectState;
import gitflow.GitflowState;

import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JTextField;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GitflowCloseTaskPanelTest extends GitflowTaskPanelTestCase {

    private static final String TASK_ID = "PROJ-1";
    private static final String CUSTOM_MESSAGE_OPTION = "HOTFIX_customHotfixCommitMessage_text";
    private static final String DONT_TAG_OPTION = "HOTFIX_dontTag_active";

    @Override
    protected void tearDown() throws Exception {
        try {
            PropertiesComponent.getInstance(getProject()).unsetValue(CUSTOM_MESSAGE_OPTION);
            PropertiesComponent.getInstance(getProject()).unsetValue(DONT_TAG_OPTION);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    public void testOffersToFinishTheLinkedFeature() throws Exception {
        linkTaskTo("feature/one");
        createBranch("feature/one");

        assertEquals(List.of("finish feature"), offeredBy(closeTaskPanel()));
    }

    public void testOffersToFinishTheLinkedHotfix() throws Exception {
        linkTaskTo("hotfix/one");
        createBranch("hotfix/one");

        assertEquals(List.of("finish hotfix"), offeredBy(closeTaskPanel()));
    }

    public void testOffersToFinishTheLinkedBugfix() throws Exception {
        linkTaskTo("bugfix/one");
        createBranch("bugfix/one");

        assertEquals(List.of("finish bugfix"), offeredBy(closeTaskPanel()));
    }

    public void testOffersNothingWhenTheTaskHasNoLink() throws Exception {
        createBranch("feature/one");

        assertEquals(List.of(), offeredBy(closeTaskPanel()));
    }

    public void testOffersNothingWhenTheLinkedBranchDoesNotExist() throws Exception {
        linkTaskTo("feature/one");

        assertEquals(List.of(), offeredBy(closeTaskPanel()));
    }

    public void testOffersNothingWhenTheLinkedBranchWasDeletedOutsideTheDialog() throws Exception {
        linkTaskTo("feature/one");
        createBranch("feature/one");
        git("branch", "-D", "feature/one");
        updateRepo();

        assertEquals(List.of(), offeredBy(closeTaskPanel()));
    }

    public void testOffersNothingWhenTheLinkedBranchIsOnlyOnTheRemote() throws Exception {
        linkTaskTo("feature/one");
        git("remote", "add", "origin", "https://example.com/repo.git");
        git("update-ref", "refs/remotes/origin/feature/one", "develop");
        updateRepo();
        assertNotNull(repo.getBranches().findRemoteBranch("origin/feature/one"));

        assertEquals(List.of(), offeredBy(closeTaskPanel()));
    }

    public void testOffersTheBranchLinkedInItsOwnProject() throws Exception {
        Project otherProject = openOtherProject();
        createBranch("feature/one");
        createBranch("bugfix/other");

        linkTaskTo(getProject(), "feature/one");
        linkTaskTo(otherProject, "bugfix/other");

        assertEquals(List.of("finish feature"), offeredBy(closeTaskPanel(getProject())));
        assertEquals(List.of("finish bugfix"), offeredBy(closeTaskPanel(otherProject)));
    }

    public void testOffersTheBranchLinkedInItsOwnProjectWhenTheOtherWasLinkedFirst() throws Exception {
        Project otherProject = openOtherProject();
        createBranch("feature/one");
        createBranch("bugfix/other");

        linkTaskTo(otherProject, "bugfix/other");
        linkTaskTo(getProject(), "feature/one");

        assertEquals(List.of("finish feature"), offeredBy(closeTaskPanel(getProject())));
        assertEquals(List.of("finish bugfix"), offeredBy(closeTaskPanel(otherProject)));
    }

    public void testOffersNothingWhenTheTaskIsLinkedOnlyInAnotherProject() throws Exception {
        Project otherProject = openOtherProject();
        createBranch("feature/one");

        linkTaskTo(getProject(), "feature/one");

        assertEquals(List.of(), offeredBy(closeTaskPanel(otherProject)));
    }

    public void testOffersTheBranchLinkedByAnEarlierVersion() throws Exception {
        linkedByAnEarlierVersionTo("feature/one");
        createBranch("feature/one");

        assertEquals(List.of("finish feature"), offeredBy(closeTaskPanel()));
    }

    public void testPrefersTheLinkOfTheProjectToTheOneOfAnEarlierVersion() throws Exception {
        linkedByAnEarlierVersionTo("feature/one");
        createBranch("feature/one");
        linkTaskTo("bugfix/one");
        createBranch("bugfix/one");

        assertEquals(List.of("finish bugfix"), offeredBy(closeTaskPanel()));
    }

    // Finishing the branch of the project must not bring the old link back
    public void testOffersNothingWhenTheBranchOfTheProjectIsGoneButTheOneOfAnEarlierVersionExists() throws Exception {
        linkedByAnEarlierVersionTo("feature/one");
        createBranch("feature/one");
        linkTaskTo("bugfix/one");

        assertEquals(List.of(), offeredBy(closeTaskPanel()));
    }

    // As with a "keep branch" option on
    public void testOffersToFinishAgainWhenASuccessfulFinishKeptTheBranch() throws Exception {
        assertOffersToFinishAgainAfter(new GitCommandResult(false, 0, List.of(), List.of()));
    }

    public void testOffersToFinishAgainWhenTheFinishFailed() throws Exception {
        assertOffersToFinishAgainAfter(new GitCommandResult(false, 1, List.of("Fatal: some error"), List.of()));
    }

    public void testRunsNoGitflowCommandWhenTheLinkedBranchDoesNotExist() throws Exception {
        linkTaskTo("feature/one");
        GitflowCloseTaskPanel panel = closeTaskPanel();

        confirmWithTicked(panel, "finish feature");

        assertEquals(List.of(), gitflowCommands);
    }

    // Also the case of a branch name edited in Open Task: it is not the one suggested from the task
    public void testPrefillsTheTagMessageWithTheNameOfTheLinkedHotfix() throws Exception {
        linkTaskTo("hotfix/qa-hotfix");
        createBranch("hotfix/qa-hotfix");

        assertEquals("Tagging hotfix qa-hotfix", tagMessageField(closeTaskPanel()).getText());
    }

    public void testLeavesACustomTagMessageWithoutTheNameAsItIs() throws Exception {
        PropertiesComponent.getInstance(getProject()).setValue(CUSTOM_MESSAGE_OPTION, "A custom message");
        linkTaskTo("hotfix/qa-hotfix");
        createBranch("hotfix/qa-hotfix");

        assertEquals("A custom message", tagMessageField(closeTaskPanel()).getText());
    }

    public void testLeavesTheTagMessageEmptyAndDisabledWhenHotfixesAreNotTagged() throws Exception {
        PropertiesComponent.getInstance(getProject()).setValue(DONT_TAG_OPTION, true);
        linkTaskTo("hotfix/qa-hotfix");
        createBranch("hotfix/qa-hotfix");

        JTextField field = tagMessageField(closeTaskPanel());

        assertEquals("", field.getText());
        assertFalse(field.isEnabled());
    }

    private void assertOffersToFinishAgainAfter(GitCommandResult finishResult) throws Exception {
        gitflowResult = finishResult;
        linkTaskTo("feature/one");
        createBranch("feature/one");
        confirmWithTicked(closeTaskPanel(), "finish feature");
        assertEquals(List.of("finishFeature one"), gitflowCommands);
        updateRepo();

        assertEquals(List.of("finish feature"), offeredBy(closeTaskPanel()));
    }

    private void linkTaskTo(String branch) {
        linkTaskTo(getProject(), branch);
    }

    private static void linkTaskTo(Project project, String branch) {
        project.getService(GitflowProjectState.class).setTaskBranch(TASK_ID, branch);
    }

    private static void linkedByAnEarlierVersionTo(String branch) {
        GitflowState saved = new GitflowState();
        saved.setTaskBranches(new HashMap<>(Map.of(TASK_ID, branch)));
        ApplicationManager.getApplication().getService(GitflowState.class).loadState(saved);
    }

    private Project openOtherProject() throws Exception {
        Path directory = FileUtil.createTempDirectory("other", null).toPath();
        return PlatformTestUtil.loadAndOpenProject(directory, getTestRootDisposable());
    }

    private GitflowCloseTaskPanel closeTaskPanel() {
        return closeTaskPanel(getProject());
    }

    private GitflowCloseTaskPanel closeTaskPanel(Project project) {
        LocalTask task = new LocalTaskImpl(TASK_ID, "Some task");
        return new GitflowCloseTaskPanel(project, task, repo);
    }

    private static List<String> offeredBy(GitflowCloseTaskPanel panel) {
        JComponent component = panel.getPanel();
        List<String> offered = new ArrayList<>();
        for (JCheckBox checkBox : UIUtil.findComponentsOfType(component, JCheckBox.class)) {
            boolean visible = true;
            for (java.awt.Component c = checkBox; c != null; c = c.getParent()) {
                visible &= c.isVisible();
            }
            if (visible) {
                offered.add(checkBox.getText());
            }
        }
        return offered;
    }

    private static JTextField tagMessageField(GitflowCloseTaskPanel panel) {
        List<JTextField> fields = UIUtil.findComponentsOfType(panel.getPanel(), JTextField.class);
        assertEquals(1, fields.size());
        return fields.get(0);
    }

    private static void confirmWithTicked(GitflowCloseTaskPanel panel, String option) {
        for (JCheckBox checkBox : UIUtil.findComponentsOfType(panel.getPanel(), JCheckBox.class)) {
            checkBox.setSelected(checkBox.getText().equals(option));
        }
        panel.commit();
        PlatformTestUtil.waitForAllBackgroundActivityToCalmDown();
    }
}
