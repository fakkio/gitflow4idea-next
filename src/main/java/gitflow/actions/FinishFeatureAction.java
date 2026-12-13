package gitflow.actions;

import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import git4idea.branch.GitBranchUtil;
import git4idea.repo.GitRepository;
import gitflow.GitflowConfigUtil;
import gitflow.ui.GitflowFinishActionAckDialog;

public class FinishFeatureAction extends AbstractBranchAction {

    String customFeatureName=null;

    public FinishFeatureAction() {
        super("Finish Feature", BranchType.Feature);
    }

    public FinishFeatureAction(GitRepository repo) {
        super(repo, "Finish Feature", BranchType.Feature);
    }

    FinishFeatureAction(GitRepository repo, String name) {
        super(repo, "Finish Feature", BranchType.Feature);
        customFeatureName=name;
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
                final String featureName;
                // Check if a feature name was specified, otherwise take name from current branch
                if (customFeatureName!=null){
                    featureName = customFeatureName;
                }
                else{
                    GitflowConfigUtil gitflowConfigUtil = GitflowConfigUtil.getInstance(myProject, myRepo);
                    featureName = gitflowConfigUtil.getFeatureNameFromBranch(currentBranchName);
                }

                this.runAction(myProject, featureName);
            }
        });

    }

    public void runAction(final Project project, final String featureName){
        super.runAction(project, null, featureName, null);

        GitflowConfigUtil gitflowConfigUtil = GitflowConfigUtil.getInstance(project, myRepo);

        finishInBackground(featureName,
                () -> String.format("The feature branch '%s%s' was merged into '%s'", branchUtil.getPrefixFeature(), featureName,
                        gitflowConfigUtil.getBaseBranch(branchUtil.getPrefixFeature() + featureName)),
                listener -> myGitflow.finishFeature(myRepo, featureName, listener));
    }

}