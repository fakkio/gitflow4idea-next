package gitflow.actions;

import com.intellij.openapi.actionSystem.ActionGroup;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.project.Project;
import git4idea.GitUtil;
import git4idea.repo.GitRepository;
import git4idea.repo.GitRepositoryManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * ActionGroup for the Gitflow popup, constructs the actions for each repo source
 */
public class GitflowPopupGroup {

    DefaultActionGroup actionGroup;
    GitRepositoryManager myRepositoryManager;
    List<GitRepository> gitRepositories;

    /**
     * @param currentRepository marked as favorite when the project has several repositories; build the
     *                          group when the popup or the menu opens, so the mark shows the current one
     */
    public GitflowPopupGroup(@NotNull Project project, boolean includeAdvanced, @Nullable GitRepository currentRepository) {
        //fetch all the git repositories from the project;
        myRepositoryManager = GitUtil.getRepositoryManager(project);
        gitRepositories = myRepositoryManager.getRepositories();

        createActionGroup(includeAdvanced, currentRepository);
    }

    /**
     * Generates the popup actions for the widget
     */
    private void createActionGroup(boolean includeAdvanced, @Nullable GitRepository currentRepository){
        actionGroup = new DefaultActionGroup();


        if (gitRepositories.size() == 1){
            ActionGroup repoActions =
                    (new RepoActions(gitRepositories.get(0), gitRepositories.get(0) == currentRepository))
                            .getRepoActionGroup(includeAdvanced);
            actionGroup.addAll(repoActions);
        }
        else{
            for (GitRepository repo : gitRepositories) {
                RepoActions repoActions = new RepoActions(repo, repo == currentRepository);
                actionGroup.add(repoActions);
            }
        }
    }

    public DefaultActionGroup getActionGroup (){

        return actionGroup;
    }
}
