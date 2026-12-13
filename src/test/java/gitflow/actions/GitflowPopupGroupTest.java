package gitflow.actions;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.Separator;
import com.intellij.openapi.vcs.ProjectLevelVcsManager;
import gitflow.ui.GitflowTaskPanelTestCase;

import java.util.ArrayList;
import java.util.List;

public class GitflowPopupGroupTest extends GitflowTaskPanelTestCase {

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        mapGit(root);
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

    public void testListsTheActionsOfTheOnlyRepositoryWithoutASubMenu() {
        GitflowPopupGroup popupGroup = new GitflowPopupGroup(getProject(), false, null);

        assertEquals(List.of(
                "InitRepoAction",
                "-- Feature", "StartFeatureAction", "FinishFeatureAction", "PublishFeatureAction", "TrackFeatureAction",
                "-- Release", "StartReleaseAction", "FinishReleaseAction", "PublishReleaseAction", "TrackReleaseAction",
                "-- Bugfix", "StartBugfixAction", "FinishBugfixAction", "PublishBugfixAction", "TrackBugfixAction",
                "-- Hotfix", "StartHotfixAction", "FinishHotfixAction", "PublishHotfixAction"
        ), names(popupGroup.getActionGroup().getChildActionsOrStubs()));
    }

    private static List<String> names(AnAction[] actions) {
        List<String> names = new ArrayList<>();
        for (AnAction action : actions) {
            names.add(action instanceof Separator separator ? "-- " + separator.getText()
                    : action.getClass().getSimpleName());
        }
        return names;
    }
}
