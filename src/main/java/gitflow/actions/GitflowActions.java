package gitflow.actions;

import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionPlaces;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.IdeFrame;
import com.intellij.openapi.wm.WindowManager;
import git4idea.actions.GitResolveConflictsAction;
import org.jetbrains.annotations.NotNull;

import javax.swing.JComponent;

/**
 * All actions associated with Gitflow
 *
 * @author Opher Vishnia / opherv.com / opherv@gmail.com
 */
public class GitflowActions {

    private static final Logger LOG = Logger.getInstance(GitflowActions.class);

    /**
     * Runs Git > Resolve Conflicts on the project, before returning: it opens the merge tool, or does nothing when
     * there are no conflicts or the project has no frame. Call it on the EDT. The action reads the project from the
     * project's frame, which 2024.2 also needs as the source of the event. Unlike {@code ActionUtil}'s methods that
     * run an action from code, {@code tryToExecute} is not deprecated in any version from 2024.2 to 2026.3.
     */
    public static void runMergeTool(@NotNull Project project) {
        IdeFrame frame = WindowManager.getInstance().getIdeFrame(project);
        JComponent frameComponent = frame == null ? null : frame.getComponent();
        if (frameComponent == null) {
            LOG.warn("Not opening the merge tool: the project has no frame");
            return;
        }
        ActionManager.getInstance().tryToExecute(new GitResolveConflictsAction(), null, frameComponent,
                ActionPlaces.UNKNOWN, true);
    }
}
