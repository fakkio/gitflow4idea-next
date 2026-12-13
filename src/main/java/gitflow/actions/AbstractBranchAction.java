package gitflow.actions;

import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.vcs.changes.ChangeListManager;
import git4idea.commands.GitCommandResult;
import git4idea.repo.GitRepository;
import gitflow.ui.NotifyUtil;
import org.jetbrains.annotations.NotNull;

import java.util.function.Function;
import java.util.function.Supplier;

public abstract class AbstractBranchAction extends GitflowAction {
    enum BranchType {
        Feature, Release, Bugfix, Hotfix
    }

    BranchType type;

    AbstractBranchAction(String actionName, BranchType type) {
        super(actionName);
        this.type = type;
    }

    AbstractBranchAction(GitRepository repo, String actionName, BranchType type) {
        super(repo, actionName);
        this.type = type;
    }


    @Override
    public void update(@NotNull AnActionEvent e) {
        if (branchUtil == null) {
            e.getPresentation().setEnabledAndVisible(false);
            return;
        }

        //Disable and hide when gitflow has not been setup
        if (branchUtil.hasGitflow() == false) {
            e.getPresentation().setEnabledAndVisible(false);
            return;
        }

        //Disable and hide when the branch-type is incorrect
        if (isActionAllowedForBranch() == false) {
            e.getPresentation().setEnabledAndVisible(false);
        } else {
            e.getPresentation().setEnabledAndVisible(true);
        }
    }

    /**
     * Finishes a branch in the background and reports how it went. When git-flow stops on a merge conflict, opens the
     * merge tool, and once the user says the merge is complete, commits it and runs the same finish again on this
     * instance, so in the same repository.
     *
     * @param branchName     the branch's name without its prefix, the title of the success notification
     * @param successMessage reads the message to show once the finish succeeds; called before finishing, which
     *                       deletes the branch and its config
     * @param finish         runs the git-flow finish with the given listener on its output
     */
    void finishInBackground(final String branchName,
                            final Supplier<String> successMessage,
                            final Function<GitflowErrorsListener, GitCommandResult> finish) {
        finishInBackground(branchName, successMessage, finish, false);
    }

    private void finishInBackground(final String branchName,
                                    final Supplier<String> successMessage,
                                    final Function<GitflowErrorsListener, GitCommandResult> finish,
                                    final boolean commitMergeFirst) {
        final GitflowErrorsListener errorLineHandler = new GitflowErrorsListener(myProject);

        new Task.Backgroundable(myProject, "Finishing " + type.name().toLowerCase() + " " + branchName, false) {
            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                if (commitMergeFirst && !commitMerge(myProject)) {
                    myRepo.update();
                    return;
                }

                String message = successMessage.get();

                GitCommandResult result = finish.apply(errorLineHandler);

                if (result.success()) {
                    NotifyUtil.notifySuccess(myProject, branchName, message);
                }
                else if (!errorLineHandler.hasMergeError) {
                    // (merge conflicts are handled in onSuccess)
                    NotifyUtil.notifyError(myProject, "Error", result.getErrorOutputAsJoinedString() + " Please have a look at the Version Control console for more details");
                }

                myRepo.update();

                if (errorLineHandler.hasMergeError) {
                    refreshAfterMergeConflict();
                }
            }

            @Override
            public void onSuccess() {
                super.onSuccess();

                if (!errorLineHandler.hasMergeError) {
                    return;
                }

                // The merge tool lists the conflicts the change list manager knows: wait for the update that
                // refreshAfterMergeConflict scheduled. handleMerge runs on the EDT; the merge is committed in the
                // background, before finishing again
                ChangeListManager.getInstance(myProject).invokeAfterUpdate(true, () -> {
                    if (!myProject.isDisposed() && handleMerge(myProject)) {
                        finishInBackground(branchName, successMessage, finish, true);
                    }
                });
            }
        }.queue();
    }

    protected boolean isActionAllowedForBranch() {
        switch (type) {
            case Feature:
                return branchUtil.isCurrentBranchFeature();
            case Release:
                return branchUtil.isCurrentBranchRelease();
            case Bugfix:
                return branchUtil.isCurrentBranchBugfix();
            case Hotfix:
                return branchUtil.isCurrentBranchHotfix();
            default:
                return false;
        }
    }
}
