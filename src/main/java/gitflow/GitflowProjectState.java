package gitflow;

import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.components.StoragePathMacros;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * The links between the tasks of a project and their Gitflow branches.
 * Task ids are only unique within a project, so the links must not be shared between projects.
 */
@State(name = "GitflowProjectState", storages = @Storage(StoragePathMacros.WORKSPACE_FILE))
public class GitflowProjectState implements PersistentStateComponent<GitflowProjectState.Links> {

    public static class Links {
        public Map<String, String> taskBranches = new HashMap<>();
    }

    private Links links = new Links();

    @NotNull
    @Override
    public synchronized Links getState() {
        // A copy: links are added from background threads, also while the state is being saved
        Links copy = new Links();
        copy.taskBranches.putAll(links.taskBranches);
        return copy;
    }

    @Override
    public synchronized void loadState(@NotNull Links state) {
        links = state;
    }

    @Nullable
    public synchronized String getTaskBranch(String taskId) {
        return links.taskBranches.get(taskId);
    }

    public synchronized void setTaskBranch(String taskId, String branchName) {
        links.taskBranches.put(taskId, branchName);
    }
}
