package gitflow;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vcs.VcsException;
import com.intellij.openapi.vfs.VirtualFile;
import git4idea.GitLocalBranch;
import git4idea.commands.Git;
import git4idea.commands.GitCommand;
import git4idea.commands.GitCommandResult;
import git4idea.commands.GitLineHandler;
import git4idea.config.GitConfigUtil;
import git4idea.repo.GitRepository;
import gitflow.ui.NotifyUtil;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 *
 *
 * @author Opher Vishnia / opherv.com / opherv@gmail.com
 */

public class GitflowConfigUtil {

    // Old git-flow AVH config keys
    public static final String BRANCH_MASTER = "gitflow.branch.master";
    public static final String BRANCH_DEVELOP = "gitflow.branch.develop";
    public static final String PREFIX_FEATURE = "gitflow.prefix.feature";
    public static final String PREFIX_RELEASE = "gitflow.prefix.release";
    public static final String PREFIX_HOTFIX = "gitflow.prefix.hotfix";
    public static final String PREFIX_BUGFIX = "gitflow.prefix.bugfix";
    public static final String PREFIX_SUPPORT = "gitflow.prefix.support";
    public static final String PREFIX_VERSIONTAG = "gitflow.prefix.versiontag";

    // New git-flow-next config keys
    public static final String BRANCH_FEATURE_PREFIX = "gitflow.branch.feature.prefix";
    public static final String BRANCH_RELEASE_PREFIX = "gitflow.branch.release.prefix";
    public static final String BRANCH_HOTFIX_PREFIX = "gitflow.branch.hotfix.prefix";
    public static final String BRANCH_BUGFIX_PREFIX = "gitflow.branch.bugfix.prefix";
    public static final String BRANCH_SUPPORT_PREFIX = "gitflow.branch.support.prefix";

    private static  Map<Project, Map<String, GitflowConfigUtil>> gitflowConfigUtilMap = new HashMap<Project, Map<String, GitflowConfigUtil>>();

    Project project;
    GitRepository repo;
    public String masterBranch;
    public String developBranch;
    public String featurePrefix;
    public String releasePrefix;
    public String hotfixPrefix;
    public String bugfixPrefix;
    public String supportPrefix;
    public String versiontagPrefix;

    /**
     * Returns the util of the repo, reading the git config the first time it is created.
     * Reads the config with git, so it must not be called from the EDT the first time.
     */
    public static GitflowConfigUtil getInstance(@NotNull Project project_, @NotNull GitRepository repo_)
    {
        return getInstance(project_, repo_, false);
    }

    /**
     * Like {@link #getInstance}, but always re-reads the git config (once, even if the util was just created).
     * Runs git, so it must be called from a background thread.
     */
    public static GitflowConfigUtil getRefreshedInstance(@NotNull Project project_, @NotNull GitRepository repo_)
    {
        return getInstance(project_, repo_, true);
    }

    private static GitflowConfigUtil getInstance(Project project_, GitRepository repo_, boolean refresh)
    {
        GitflowConfigUtil instance;
        boolean created = false;

        synchronized (gitflowConfigUtilMap) {
            Map<String, GitflowConfigUtil> innerMap = gitflowConfigUtilMap.get(project_);
            if (innerMap == null) {
                innerMap = new HashMap<String, GitflowConfigUtil>();
                gitflowConfigUtilMap.put(project_, innerMap);
                final Map<String, GitflowConfigUtil> projectMap = innerMap;
                Disposer.register(project_, () -> {
                    synchronized (gitflowConfigUtilMap) {
                        gitflowConfigUtilMap.remove(project_, projectMap);
                    }
                });
            }

            instance = innerMap.get(repo_.getPresentableUrl());
            if (instance == null) {
                instance = new GitflowConfigUtil(project_, repo_);
                innerMap.put(repo_.getPresentableUrl(), instance);
                created = true;

                final Map<String, GitflowConfigUtil> repoMap = innerMap;
                Disposer.register(repo_, () -> {
                    synchronized (gitflowConfigUtilMap) {
                        repoMap.remove(repo_.getPresentableUrl());
                    }
                });
            }
        }

        // Outside the lock: it runs git, which can be slow
        if (created || refresh) {
            instance.update();
        }

        return instance;
    }

    /**
     * The prefixes git-flow would suggest when it sets up a repository: those of the system git config, then of the
     * global one. Runs git, so it must not be called from the EDT.
     */
    public static PrefixSuggestions readPrefixSuggestions(@NotNull Project project, @NotNull VirtualFile root) {
        return PrefixSuggestions.of(readPrefixes(project, root, "--system"), readPrefixes(project, root, "--global"));
    }

    /** The {@code gitflow.prefix.*} values of one git config scope, by key; none when git fails to read them. */
    private static Map<String, String> readPrefixes(Project project, VirtualFile root, String scope) {
        GitLineHandler h = new GitLineHandler(project, root, GitCommand.CONFIG);
        h.setSilent(true);
        h.addParameters(scope, "--null", "--get-regexp", "^gitflow\\.prefix\\.");
        GitCommandResult result = Git.getInstance().runCommand(h);

        // Exit code 1 when no key matches, or the scope has no config file
        if (!result.success()) {
            return new HashMap<>();
        }
        return parseEntries(result.getOutputAsJoinedString());
    }

    /**
     * The values in the output of {@code git config --null --get-regexp}, by key. A key listed more than once takes
     * its last value, and one listed without a value counts as missing.
     */
    private static Map<String, String> parseEntries(String output) {
        Map<String, String> values = new HashMap<>();
        // Each entry is the key, a newline and the value, ended by a NUL; a key without a value has no newline
        for (String entry : output.split("\u0000")) {
            int newline = entry.indexOf('\n');
            if (newline >= 0) {
                values.put(entry.substring(0, newline).trim(), entry.substring(newline + 1));
            } else {
                values.remove(entry.trim());
            }
        }
        return values;
    }

    GitflowConfigUtil(Project project_, GitRepository repo_){
        project = project_;
        repo = repo_;
    }

    /**
     * Sets the fields from the output of {@code git config --null --get-regexp ^gitflow\.} and the names of the
     * local branches.
     */
    void readFrom(String gitConfigOutput, Collection<String> localBranches) {
        Map<String, String> entries = parseEntries(gitConfigOutput);

        detectGitflowNextBranches(entries, localBranches);
        // If detection didn't find branches, try old AVH format
        if (masterBranch == null || developBranch == null) {
            masterBranch = entries.get(BRANCH_MASTER);
            developBranch = entries.get(BRANCH_DEVELOP);
        }

        // Prefixes: try old format first, then new format
        featurePrefix = firstSet(entries, PREFIX_FEATURE, BRANCH_FEATURE_PREFIX);
        releasePrefix = firstSet(entries, PREFIX_RELEASE, BRANCH_RELEASE_PREFIX);
        hotfixPrefix = firstSet(entries, PREFIX_HOTFIX, BRANCH_HOTFIX_PREFIX);
        bugfixPrefix = firstSet(entries, PREFIX_BUGFIX, BRANCH_BUGFIX_PREFIX);
        supportPrefix = firstSet(entries, PREFIX_SUPPORT, BRANCH_SUPPORT_PREFIX);
        versiontagPrefix = entries.get(PREFIX_VERSIONTAG);
    }

    private static String firstSet(Map<String, String> entries, String key, String fallbackKey) {
        String value = entries.get(key);
        return value != null ? value : entries.get(fallbackKey);
    }

    /**
     * Detects git-flow-next base branches among the local branches: those with type=base. The production branch has
     * no parent, the development branch has one, and its parent names the production branch if no branch did.
     */
    private void detectGitflowNextBranches(Map<String, String> entries, Collection<String> localBranches) {
        String developCandidate = null;
        String productionCandidate = null;

        for (String branchName : localBranches) {
            if ("base".equals(entries.get("gitflow.branch." + branchName + ".type"))) {
                String parent = entries.get("gitflow.branch." + branchName + ".parent");

                if (parent == null || parent.isEmpty()) {
                    productionCandidate = branchName;
                } else {
                    developCandidate = branchName;
                    if (productionCandidate == null) {
                        productionCandidate = parent;
                    }
                }
            }

            if (productionCandidate != null && developCandidate != null) {
                break;
            }
        }

        masterBranch = productionCandidate;
        developBranch = developCandidate;
    }

    /**
     * Re-reads the config from git, with a single process.
     * Must not be called from the EDT: it can take seconds where starting a process is slow.
     */
    public void update(){
        GitLineHandler h = new GitLineHandler(project, repo.getRoot(), GitCommand.CONFIG);
        h.setSilent(true);
        h.addParameters("--null", "--get-regexp", "^gitflow\\.");
        GitCommandResult result = Git.getInstance().runCommand(h);

        try {
            // Exit code 1 when no key matches: the repo has no gitflow config
            String output = result.getExitCode() == 1 ? "" : result.getOutputOrThrow();
            List<String> localBranches = new ArrayList<>();
            for (GitLocalBranch branch : repo.getBranches().getLocalBranches()) {
                localBranches.add(branch.getName());
            }
            readFrom(output, localBranches);
        } catch (VcsException e) {
            NotifyUtil.notifyError(project, "Config error", e);
        }
    }


    public String getFeatureNameFromBranch(String branchName){
        return branchName.substring(branchName.indexOf(featurePrefix)+featurePrefix.length(),branchName.length());
    }

    public String getReleaseNameFromBranch(String branchName){
        return branchName.substring(branchName.indexOf(releasePrefix) + releasePrefix.length(), branchName.length());
    }

    public String getHotfixNameFromBranch(String branchName){
        return branchName.substring(branchName.indexOf(hotfixPrefix) + hotfixPrefix.length(), branchName.length());
    }

    public String getBugfixNameFromBranch(String branchName){
        return branchName.substring(branchName.indexOf(bugfixPrefix)+bugfixPrefix.length(),branchName.length());
    }

    public String getRemoteNameFromBranch(String branchName){
        return branchName.substring(0,branchName.indexOf("/"));
    }

    public void setMasterBranch(String branchName)
    {
        masterBranch = branchName;
        VirtualFile root = repo.getRoot();
        try {
            GitConfigUtil.setValue(project, root, BRANCH_MASTER, branchName);
        } catch (VcsException e) {
            NotifyUtil.notifyError(project, "Config error", e);
        }
    }

    public void setDevelopBranch(String branchName) {
        developBranch = branchName;
        VirtualFile root = repo.getRoot();
        try {
            GitConfigUtil.setValue(project, root, BRANCH_DEVELOP, branchName);
        } catch (VcsException e) {
            NotifyUtil.notifyError(project, "Config error", e);
        }
    }

    public void setReleasePrefix(String prefix) {
        releasePrefix = prefix;
        VirtualFile root = repo.getRoot();

        try {
            GitConfigUtil.setValue(project, root, PREFIX_RELEASE, prefix);
        } catch (VcsException e) {
            NotifyUtil.notifyError(project, "Config error", e);
        }
    }

    public void setFeaturePrefix(String prefix) {
        featurePrefix = prefix;
        VirtualFile root = repo.getRoot();

        try {
            GitConfigUtil.setValue(project, root, PREFIX_FEATURE, prefix);
        } catch (VcsException e) {
            NotifyUtil.notifyError(project, "Config error", e);
        }
    }

    public void setHotfixPrefix(String prefix) {
        hotfixPrefix = prefix;
        VirtualFile root = repo.getRoot();

        try {
            GitConfigUtil.setValue(project, root, PREFIX_HOTFIX, prefix);
        } catch (VcsException e) {
            NotifyUtil.notifyError(project, "Config error", e);
        }
    }

    public void setBugfixPrefix(String prefix) {
        bugfixPrefix = prefix;
        VirtualFile root = repo.getRoot();

        try {
            GitConfigUtil.setValue(project, root, PREFIX_BUGFIX, prefix);
        } catch (VcsException e) {
            NotifyUtil.notifyError(project, "Config error", e);
        }
    }

    public void setSupportPrefix(String prefix) {
        supportPrefix = prefix;
        VirtualFile root = repo.getRoot();

        try {
            GitConfigUtil.setValue(project, root, PREFIX_SUPPORT, prefix);
        } catch (VcsException e) {
            NotifyUtil.notifyError(project, "Config error", e);
        }
    }

    public void setVersionPrefix(String prefix) {
        versiontagPrefix = prefix;
        VirtualFile root = repo.getRoot();

        try {
            GitConfigUtil.setValue(project, root, PREFIX_VERSIONTAG, prefix);
        } catch (VcsException e) {
            NotifyUtil.notifyError(project, "Config error", e);
        }
    }

    // this still reads from config because it always runs from an action and never from the EDT
    public String getBaseBranch(String branchName){

        VirtualFile root = repo.getRoot();

        String baseBranch=null;
        try{
            baseBranch = GitConfigUtil.getValue(project, root, "gitflow.branch."+branchName+".base");
        }
        catch (VcsException e) {
            NotifyUtil.notifyError(project, "Config error", e);
        }

        return baseBranch;
    }
}
