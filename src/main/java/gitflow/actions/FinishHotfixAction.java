package gitflow.actions;

import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import git4idea.branch.GitBranchUtil;
import git4idea.repo.GitRepository;
import gitflow.GitflowConfigUtil;
import gitflow.GitflowConfigurable;
import gitflow.ui.GitflowFinishActionAckDialog;

public class FinishHotfixAction extends AbstractBranchAction {

    public FinishHotfixAction() {
        super("Finish Hotfix", BranchType.Hotfix);
    }
    public FinishHotfixAction(GitRepository repo) {
        super(repo, "Finish Hotfix", BranchType.Hotfix);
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


            if (currentBranchName.isEmpty() == false){

                GitflowConfigUtil gitflowConfigUtil = GitflowConfigUtil.getInstance(myProject, myRepo);
                //TODO HOTFIX NAME
                final String hotfixName = gitflowConfigUtil.getHotfixNameFromBranch(currentBranchName);

                final String tagMessage;
                String tagMessageTemplate = GitflowConfigurable.getOptionTextString(myProject, "HOTFIX_customHotfixCommitMessage").replace("%name%", hotfixName);

                if (GitflowConfigurable.isOptionActive(myProject, "HOTFIX_dontTag")) {
                    tagMessage = "";
                }
                else {
                    tagMessage = Messages.showInputDialog(myProject, "Enter the tag message:", "Finish Hotfix", Messages.getQuestionIcon(), tagMessageTemplate, null);
                }

                this.runAction(e.getProject(), hotfixName, tagMessage);

            }
        });

    }

    public void runAction(final Project project, final String hotfixName, final String tagMessage){
        super.runAction(project, null, hotfixName, null);

        if (tagMessage!=null){
            finishInBackground(hotfixName,
                    () -> String.format("The hotfix branch '%s%s' was merged into '%s' and '%s'", branchUtil.getPrefixHotfix(), hotfixName, branchUtil.getBranchnameDevelop(), branchUtil.getBranchnameMaster()),
                    listener -> myGitflow.finishHotfix(myRepo, hotfixName, tagMessage, listener));
        }
    }

}