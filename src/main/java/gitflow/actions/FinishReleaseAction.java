package gitflow.actions;

import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.ui.Messages;
import git4idea.branch.GitBranchUtil;
import git4idea.commands.GitCommandResult;
import git4idea.repo.GitRepository;
import gitflow.GitflowConfigUtil;
import gitflow.GitflowConfigurable;
import gitflow.ui.GitflowFinishActionAckDialog;
import gitflow.ui.NotifyUtil;
import org.jetbrains.annotations.NotNull;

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

                finishRelease(releaseName, tagMessage);
            }
        });
    }

    /**
     * Finishes the release in the background; once the user has resolved a merge conflict, finishes it again in the
     * same repository, with the same tag message
     */
    private void finishRelease(final String releaseName, final String tagMessage) {
        final GitflowErrorsListener errorLineHandler = new GitflowErrorsListener(myProject);

        new Task.Backgroundable(myProject,"Finishing release "+releaseName,false){
            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                GitCommandResult result =  myGitflow.finishRelease(myRepo, releaseName, tagMessage, errorLineHandler);

                if (result.success()) {
                    String finishedReleaseMessage = String.format("The release branch '%s%s' was merged into '%s' and '%s'", branchUtil.getPrefixRelease(), releaseName, branchUtil.getBranchnameDevelop(), branchUtil.getBranchnameMaster());
                    NotifyUtil.notifySuccess(myProject, releaseName, finishedReleaseMessage);
                }
                else if(errorLineHandler.hasMergeError){
                    // (merge errors are handled in the onSuccess handler)
                }
                else {
                    NotifyUtil.notifyError(myProject, "Error", result.getErrorOutputAsJoinedString() + " Please have a look at the Version Control console for more details");
                }

                myRepo.update();

            }

            @Override
            public void onSuccess() {
                super.onSuccess();

                //merge conflicts if necessary
                if (errorLineHandler.hasMergeError && handleMerge(myProject)) {
                    finishRelease(releaseName, tagMessage);
                }
            }

        }.queue();
    }

}
