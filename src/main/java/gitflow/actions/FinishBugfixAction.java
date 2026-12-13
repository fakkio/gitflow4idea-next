package gitflow.actions;

import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import git4idea.branch.GitBranchUtil;
import git4idea.repo.GitRepository;
import gitflow.GitflowConfigUtil;
import gitflow.ui.GitflowFinishActionAckDialog;

public class FinishBugfixAction extends AbstractBranchAction {

    String customBugfixName =null;

    public FinishBugfixAction() {
        super("Finish Bugfix", BranchType.Bugfix);
    }

    public FinishBugfixAction(GitRepository repo) {
        super(repo, "Finish Bugfix", BranchType.Bugfix);
    }

    FinishBugfixAction(GitRepository repo, String name) {
        super(repo, "Finish Bugfix", BranchType.Bugfix);
        customBugfixName =name;
    }

    @Override
    public void actionPerformed(AnActionEvent e) {
        super.actionPerformed(e);

        GitflowFinishActionAckDialog ackDialog = new GitflowFinishActionAckDialog(myProject);
        ackDialog.show();

        if(!ackDialog.isOK()) {
            return;
        }

        runReadAction(() -> {
            String currentBranchName = GitBranchUtil.getBranchNameOrRev(myRepo);
            if (currentBranchName.isEmpty()==false){

                final AnActionEvent event=e;
                final String bugfixName;
                // Check if a bugfix name was specified, otherwise take name from current branch
                if (customBugfixName !=null){
                    bugfixName = customBugfixName;
                }
                else{
                    GitflowConfigUtil gitflowConfigUtil = GitflowConfigUtil.getInstance(myProject, myRepo);
                    bugfixName = gitflowConfigUtil.getBugfixNameFromBranch(currentBranchName);
                }

                this.runAction(myProject, bugfixName);
            }
        });

    }

    public void runAction(final Project project, final String bugfixName){
        super.runAction(project, null, bugfixName, null);

        GitflowConfigUtil gitflowConfigUtil = GitflowConfigUtil.getInstance(project, myRepo);

        finishInBackground(bugfixName,
                () -> String.format("The bugfix branch '%s%s' was merged into '%s'", branchUtil.getPrefixBugfix(), bugfixName,
                        gitflowConfigUtil.getBaseBranch(branchUtil.getPrefixBugfix() + bugfixName)),
                listener -> myGitflow.finishBugfix(myRepo, bugfixName, listener));
    }

}