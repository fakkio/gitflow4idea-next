package gitflow.ui;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.ServiceManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.VcsTaskHandler;
import com.intellij.tasks.Task;
import com.intellij.tasks.TaskManager;
import com.intellij.tasks.impl.TaskManagerImpl;
import com.intellij.tasks.ui.TaskDialogPanel;
import git4idea.repo.GitRepository;
import gitflow.GitflowBranchUtil;
import gitflow.GitflowBranchUtilManager;
import gitflow.GitflowConfigurable;
import gitflow.GitflowState;
import gitflow.actions.FinishBugfixAction;
import gitflow.actions.FinishFeatureAction;
import gitflow.actions.FinishHotfixAction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;

public class GitflowCloseTaskPanel extends TaskDialogPanel {
    private JPanel myPanel;
    private JCheckBox finishFeatureCheckbox;
    private JCheckBox finishHotfixCheckbox;
    private JPanel finishHotfixPanel;
    private JTextField tagMessageTextField;
    private JPanel finishFeaturePanel;
    private JPanel finishBugfixPanel;
    private JCheckBox finishBugfixCheckBox;

    private Project myProject;
    private Task myTask;
    private GitRepository myRepo;
    private GitflowBranchUtil gitflowBranchUtil;
    private TaskManagerImpl myTaskManager;
    private VcsTaskHandler myVcsTaskHandler;
    private String tagMessage;

    final private GitflowState gitflowState;

    // Full name of the branch linked to the task, null when there is none to finish.
    // Read once, when the dialog opens, so that what is offered is also what is run.
    @Nullable
    final private String finishableBranchName;

    GitflowCloseTaskPanel(Project project, Task task, GitRepository repo){
        myProject = project;
        myTask = task;
        myRepo = repo;
        gitflowState = ApplicationManager.getApplication().getService(GitflowState.class);
        finishableBranchName = findFinishableBranch();

        gitflowBranchUtil = GitflowBranchUtilManager.getBranchUtil(myRepo);
        myTaskManager = (TaskManagerImpl) TaskManager.getManager(project);
        VcsTaskHandler[] vcsTaskHAndlers = VcsTaskHandler.getAllHandlers(project);
        if (vcsTaskHAndlers.length > 0){
            //todo handle case of multiple vcs handlers
            myVcsTaskHandler = vcsTaskHAndlers[0];
        }


        String branchName = myVcsTaskHandler != null
                ? myVcsTaskHandler.cleanUpBranchName(myTaskManager.constructDefaultBranchName(task))
                : myTaskManager.suggestBranchName(task);
        
        if (GitflowConfigurable.isOptionActive(project, "HOTFIX_dontTag")) {
            tagMessage="";
            tagMessageTextField.setEnabled(false);
            tagMessageTextField.setToolTipText("Hotfix tagging is disabled in Gitflow options");

        }
        else{
            tagMessage = GitflowConfigurable.getOptionTextString(project, "HOTFIX_customHotfixCommitMessage").replace("%name%", branchName);
            tagMessageTextField.setToolTipText(null);
        }

        tagMessageTextField.setText(tagMessage);

    }

    // The link outlives its branch, which may have been finished or deleted since
    @Nullable
    private String findFinishableBranch() {
        String branchName = gitflowState.getTaskBranch(myTask.getId());
        if (branchName == null || myRepo.getBranches().findLocalBranch(branchName) == null) {
            return null;
        }
        return branchName;
    }

    @NotNull
    @Override
    public JComponent getPanel() {
        if (finishableBranchName != null) {
            myPanel.setVisible(true);
            if (gitflowBranchUtil.isBranchFeature(finishableBranchName)) {
                finishFeaturePanel.setVisible(true);
                finishHotfixPanel.setVisible(false);
                finishBugfixPanel.setVisible(false);
            } else if (gitflowBranchUtil.isBranchHotfix(finishableBranchName)) {
                finishFeaturePanel.setVisible(false);
                finishHotfixPanel.setVisible(true);
                finishBugfixPanel.setVisible(false);
            } else if (gitflowBranchUtil.isBranchBugfix(finishableBranchName)) {
                finishFeaturePanel.setVisible(false);
                finishHotfixPanel.setVisible(false);
                finishBugfixPanel.setVisible(true);
            }
        }
        else{
            myPanel.setVisible(false);
        }

        return myPanel;
    }

    @Override
    public void commit() {
        if (finishableBranchName != null) {
            String taskBranchName = gitflowBranchUtil.stripFullBranchName(finishableBranchName);

            if (finishFeatureCheckbox.isSelected()) {
                FinishFeatureAction action = new FinishFeatureAction(myRepo);
                action.runAction(myProject, taskBranchName);
            } else if (finishHotfixCheckbox.isSelected()) {
                FinishHotfixAction action = new FinishHotfixAction(myRepo);
                action.runAction(myProject, taskBranchName, tagMessageTextField.getText());
             } else if (finishBugfixCheckBox.isSelected()) {
                FinishBugfixAction action = new FinishBugfixAction(myRepo);
                action.runAction(myProject, taskBranchName);
            }
        }
    }
}
