package gitflow.actions;

import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.application.Application;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.ServiceManager;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.vcs.VcsException;
import com.intellij.openapi.vcs.changes.VcsDirtyScopeManager;
import com.intellij.openapi.vfs.VfsUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import git4idea.branch.GitBranchUtil;
import git4idea.merge.GitMerger;
import git4idea.repo.GitRepository;
import gitflow.Gitflow;
import gitflow.GitflowBranchUtil;
import gitflow.GitflowBranchUtilManager;
import gitflow.IDEAUtils;
import gitflow.ui.NotifyUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;

public abstract class GitflowAction extends DumbAwareAction {

    Project myProject;
    Gitflow myGitflow = ApplicationManager.getApplication().getService(Gitflow.class);
    ArrayList<GitRepository> repos = new ArrayList<GitRepository>();
    GitRepository myRepo;
    GitflowBranchUtil branchUtil;

    VirtualFileManager virtualFileMananger;

    GitflowAction( String actionName){ super(actionName); }

    GitflowAction(GitRepository repo, String actionName){
        super(actionName);
        myRepo = repo;

        branchUtil = GitflowBranchUtilManager.getBranchUtil(myRepo);
    }

    // EDT: update() of the subclasses runs no git, and reads cached branch lists that the start dialogs change on the EDT
    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.EDT;
    }

    @Override
    public void actionPerformed(AnActionEvent e) {
        Project project = IDEAUtils.getActiveProject();

        // if repo isn't set explicitly, such as in the case of starting from keyboard shortcut, infer it
        if (myRepo == null){
            myRepo = GitBranchUtil.guessRepositoryForOperation(project, e.getDataContext());
        }
        setup(project);
    }

    private void setup(Project project){
        myProject = project;
        virtualFileMananger = VirtualFileManager.getInstance();
        repos.add(myRepo);

        branchUtil= GitflowBranchUtilManager.getBranchUtil(myRepo);
    }

    public void runAction(final Project project, final String baseBranchName, final String branchName, @Nullable final Runnable callInAwtLater){
        setup(project);
    }

    /**
     * Refreshes the repository's files from disk after git-flow stopped on a merge conflict, and has the change list
     * manager update their status, so that the merge tool {@link #handleMerge(Project)} opens lists the conflicts.
     * Refreshing synchronously is a slow operation, which the IDE reports as an error on the EDT, so call it off the
     * EDT, then call {@link #handleMerge(Project)} once the change list manager is up to date.
     */
    void refreshAfterMergeConflict() {
        VirtualFile root = myRepo.getRoot();
        VfsUtil.markDirtyAndRefresh(false, true, true, root);
        VcsDirtyScopeManager.getInstance(myProject).dirDirtyRecursively(root);
    }

    /**
     * Opens the merge tool, then asks the user whether the merge is complete. Runs on the EDT, so it runs no git and
     * refreshes no files: call it once {@link #refreshAfterMergeConflict()} is done and the change list manager has
     * updated. Once the user says yes, commit the merge with {@link #commitMerge(Project)} from a background thread.
     *
     * @return true if the user says the merge is complete, false otherwise
     */
    public boolean handleMerge(final Project project) {
        GitflowActions.runMergeTool(project);
        return askUserForMergeSuccess(project);
    }

    private static boolean askUserForMergeSuccess(Project myProject) {
        //if merge was completed successfully, finish the action
        //note that if it wasn't intellij is left in the "merging state", and git4idea provides no UI way to resolve it
        //merging can be done via intellij itself or any other util
        int answer = Messages.showYesNoDialog(myProject, "Was the merge completed succesfully?", "Merge", Messages.getQuestionIcon());
        if (answer==0){
            return true;
        }
        else{

	        NotifyUtil.notifyInfo(myProject,"Merge incomplete","To manually complete the merge choose VCS > Git > Resolve Conflicts.\n" +
			        "Once done, commit the merged files.\n");
            return false;
        }


    }

    /**
     * Commits the merge the user completed in {@link #handleMerge(Project)}. Runs git, so call it off the EDT.
     *
     * @return true if the merge was committed, false if committing it failed, which the user is told about
     */
    boolean commitMerge(final Project project) {
        myRepo.update();

        GitMerger gitMerger = new GitMerger(project);
        try {
            gitMerger.mergeCommit(gitMerger.getMergingRoots());
            return true;
        } catch (VcsException e) {
            NotifyUtil.notifyError(project, "Error", "Error committing merge result: " + e.getMessage());
            return false;
        }
    }

    protected void runReadAction(Runnable runnable) {
        Application application = ApplicationManager.getApplication();
        application.runReadAction(runnable);
    }

}
