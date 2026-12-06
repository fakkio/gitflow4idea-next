package gitflow.ui;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.tasks.impl.LocalTaskImpl;
import gitflow.GitflowProjectState;
import gitflow.GitflowState;

import java.util.List;

public class GitflowOpenTaskPanelTest extends GitflowTaskPanelTestCase {

    private static final String TASK_ID = "LOCAL-00001";

    // Git is mapped to no directory of the project: the panel works on the repository it is given
    public void testStartsTheFeatureInTheRepositoryItIsGiven() {
        startFeature("one");

        assertEquals(List.of("startFeature one"), gitflowCommands);
        assertEquals(List.of(repo), gitflowRepositories);
    }

    public void testLinksTheTaskInItsProjectOnly() {
        startFeature("one");

        assertEquals(List.of("startFeature one"), gitflowCommands);
        assertEquals("feature/one", getProject().getService(GitflowProjectState.class).getTaskBranch(TASK_ID));
        assertNull(ApplicationManager.getApplication().getService(GitflowState.class).getTaskBranch(TASK_ID));
    }

    private void startFeature(String name) {
        startFeature(new GitflowOpenTaskPanel(getProject(), new LocalTaskImpl(TASK_ID, "Some task"), repo), name);
    }
}
