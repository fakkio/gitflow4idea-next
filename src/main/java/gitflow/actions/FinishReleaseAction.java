package gitflow.actions;

import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.ui.Messages;
import git4idea.branch.GitBranchUtil;
import git4idea.repo.GitRepository;
import gitflow.GitflowConfigUtil;
import gitflow.GitflowConfigurable;
import gitflow.ui.GitflowFinishActionAckDialog;

public class FinishReleaseAction extends AbstractBranchAction {

    FinishReleaseAction() {
        super("Finish Release", AbstractBranchAction.BranchType.Release);
    }

    FinishReleaseAction(GitRepository repo) {
        super(repo, "Finish Release", BranchType.Release);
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

                GitflowConfigUtil gitflowConfigUtil = GitflowConfigUtil.getInstance(myProject, myRepo);
                String releaseName = gitflowConfigUtil.getReleaseNameFromBranch(currentBranchName);

                String tagMessage;
                if (GitflowConfigurable.isOptionActive(myProject, "RELEASE_dontTag")) {
                    tagMessage="";
                }
                else{
                    String tagMessageTemplate = GitflowConfigurable.getOptionTextString(myProject, "RELEASE_customTagCommitMessage").replace("%name%", releaseName);
                    tagMessage = Messages.showInputDialog(myProject, "Enter the tag message:", "Finish Release", Messages.getQuestionIcon(), tagMessageTemplate, null);
                    if (tagMessage==null){
                        return;
                    }
                }

                finishInBackground(releaseName,
                        () -> String.format("The release branch '%s%s' was merged into '%s' and '%s'", branchUtil.getPrefixRelease(), releaseName, branchUtil.getBranchnameDevelop(), branchUtil.getBranchnameMaster()),
                        listener -> myGitflow.finishRelease(myRepo, releaseName, tagMessage, listener));
            }
        });
    }

}
