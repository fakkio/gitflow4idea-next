package gitflow;

import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import git4idea.branch.GitBranchUtil;
import gitflow.actions.GitflowPopupGroup;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class GitflowMenu extends ActionGroup {
    public GitflowMenu() {
        super("Gitflow", true);
    }

    // getChildren() builds the actions from the repositories, and finds the current one from the data context alone
    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @NotNull
    @Override
    public AnAction[] getChildren(@Nullable AnActionEvent anActionEvent) {
        if (anActionEvent == null) {
            return new AnAction[0];
        }

        Project project = anActionEvent.getProject();
        if (project == null) {
            return new AnAction[0];
        }

        GitflowPopupGroup popupGroup = new GitflowPopupGroup(project, true,
                GitBranchUtil.guessRepositoryForOperation(project, anActionEvent.getDataContext()));

        return popupGroup.getActionGroup().getChildren(anActionEvent);
    }
}
