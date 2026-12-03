package gitflow.ui;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.vcs.ProjectLevelVcsManager;
import com.intellij.openapi.vcs.VcsDirectoryMapping;
import com.intellij.tasks.impl.LocalTaskImpl;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.util.ui.UIUtil;
import git4idea.GitVcs;
import git4idea.repo.GitRepositoryManager;
import gitflow.GitflowProjectState;
import gitflow.GitflowState;

import javax.swing.JRadioButton;
import javax.swing.JTextField;
import java.util.List;

public class GitflowOpenTaskPanelTest extends GitflowTaskPanelTestCase {

    private static final String TASK_ID = "LOCAL-00001";

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        // The panel takes the repository of the project, so git must be mapped in it
        ProjectLevelVcsManager.getInstance(getProject())
                .setDirectoryMappings(List.of(new VcsDirectoryMapping(root.getPath(), GitVcs.NAME)));
        // The mapping is applied in the background
        PlatformTestUtil.waitWithEventsDispatching("Git is not mapped",
                () -> !GitRepositoryManager.getInstance(getProject()).getRepositories().isEmpty(), 30);
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            ProjectLevelVcsManager.getInstance(getProject()).setDirectoryMappings(List.of());
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    public void testLinksTheTaskInItsProjectOnly() {
        startFeature("one");

        assertEquals(List.of("startFeature one"), gitflowCommands);
        assertEquals("feature/one", getProject().getService(GitflowProjectState.class).getTaskBranch(TASK_ID));
        assertNull(ApplicationManager.getApplication().getService(GitflowState.class).getTaskBranch(TASK_ID));
    }

    private void startFeature(String name) {
        GitflowOpenTaskPanel panel = new GitflowOpenTaskPanel(getProject(), new LocalTaskImpl(TASK_ID, "Some task"), repo);
        for (JRadioButton button : UIUtil.findComponentsOfType(panel.getPanel(), JRadioButton.class)) {
            if (button.getText().equals("Start Feature")) {
                button.setSelected(true);
            }
        }
        for (JTextField field : UIUtil.findComponentsOfType(panel.getPanel(), JTextField.class)) {
            if (field.isEnabled()) {
                field.setText(name);
            }
        }
        panel.commit();
        PlatformTestUtil.waitForAllBackgroundActivityToCalmDown();
    }
}
