package gitflow.ui;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vcs.ProjectLevelVcsManager;
import com.intellij.openapi.vcs.VcsDirectoryMapping;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.ServiceContainerUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.util.ui.UIUtil;
import git4idea.GitVcs;
import git4idea.commands.GitCommandResult;
import git4idea.repo.GitRepository;
import git4idea.repo.GitRepositoryImpl;
import git4idea.repo.GitRepositoryManager;
import gitflow.Gitflow;
import gitflow.GitflowBranchUtilManager;
import gitflow.GitflowProjectState;
import gitflow.GitflowState;
import gitflow.GitflowVersionTester;

import javax.swing.JRadioButton;
import javax.swing.JTextField;
import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Runs against a real git repository, with the git-flow commands recorded instead of run.
 */
public abstract class GitflowTaskPanelTestCase extends BasePlatformTestCase {

    protected final List<String> gitflowCommands = Collections.synchronizedList(new ArrayList<>());
    protected final List<GitRepository> gitflowRepositories = Collections.synchronizedList(new ArrayList<>());
    protected volatile GitCommandResult gitflowResult = new GitCommandResult(false, 0, List.of(), List.of());
    protected File root;
    protected GitRepository repo;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        root = FileUtil.createTempDirectory("gitflow", null);
        initGitflow(root);

        VirtualFile rootFile = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(root);
        repo = onPooledThread(() -> {
            GitRepository created = GitRepositoryImpl.createInstance(rootFile, getProject(), getTestRootDisposable());
            GitflowBranchUtilManager.setupBranchUtil(getProject(), created);
            return created;
        });

        ServiceContainerUtil.replaceService(ApplicationManager.getApplication(), Gitflow.class,
                recordingGitflow(), getTestRootDisposable());
        ServiceContainerUtil.replaceService(ApplicationManager.getApplication(), GitflowState.class,
                new GitflowState(), getTestRootDisposable());
        ServiceContainerUtil.replaceService(getProject(), GitflowProjectState.class,
                new GitflowProjectState(), getTestRootDisposable());
        // The light project outlives the test: start every test with no git-flow version checked
        ServiceContainerUtil.replaceService(getProject(), GitflowVersionTester.class,
                new GitflowVersionTester(getProject()), getTestRootDisposable());
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            Disposer.dispose(repo);
            FileUtil.delete(root);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    // Repositories reach the project's GitRepositoryManager only through the VCS mappings
    protected void mapGit(File... roots) {
        List<VcsDirectoryMapping> mappings = new ArrayList<>();
        for (File mapped : roots) {
            mappings.add(new VcsDirectoryMapping(mapped.getPath(), GitVcs.NAME));
        }
        ProjectLevelVcsManager.getInstance(getProject()).setDirectoryMappings(mappings);
        // The mapping is applied in the background
        PlatformTestUtil.waitWithEventsDispatching("Git is not mapped",
                () -> GitRepositoryManager.getInstance(getProject()).getRepositories().size() == roots.length, 30);
    }

    // A repository with master and develop, set up for git-flow
    protected static void initGitflow(File directory) throws Exception {
        gitIn(directory, "init", "-q");
        gitIn(directory, "symbolic-ref", "HEAD", "refs/heads/master");
        gitIn(directory, "-c", "user.name=test", "-c", "user.email=test@example.com",
                "commit", "-q", "--allow-empty", "--no-gpg-sign", "-m", "initial");
        gitIn(directory, "branch", "develop");
        gitIn(directory, "config", "gitflow.branch.master", "master");
        gitIn(directory, "config", "gitflow.branch.develop", "develop");
        for (String type : List.of("feature", "release", "hotfix", "bugfix", "support")) {
            gitIn(directory, "config", "gitflow.prefix." + type, type + "/");
        }
        gitIn(directory, "config", "gitflow.prefix.versiontag", "v");
    }

    // Starts a feature as the user would in the Open Task dialog
    protected static void startFeature(GitflowOpenTaskPanel panel, String name) {
        for (JRadioButton button : UIUtil.findComponentsOfType(panel.getPanel(), JRadioButton.class)) {
            if (button.getText().equals("Start Feature")) {
                button.setSelected(true);
            }
        }
        for (JTextField field : UIUtil.findComponentsOfType(panel.getPanel(), JTextField.class)) {
            if (field.isEnabled()) {
                field.setText(name);
            }
        }
        panel.commit();
        PlatformTestUtil.waitForAllBackgroundActivityToCalmDown();
    }

    // Deleted with the test
    protected File createTempDirectory(String prefix) throws Exception {
        File directory = FileUtil.createTempDirectory(prefix, null);
        Disposer.register(getTestRootDisposable(), () -> FileUtil.delete(directory));
        return directory;
    }

    protected static File fileIn(File directory) throws Exception {
        File file = new File(directory, "src/Main.java");
        FileUtil.writeToFile(file, "class Main {}");
        return file;
    }

    protected static VirtualFile virtualFile(File file) {
        VirtualFile found = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(file);
        assertNotNull(file.getPath(), found);
        return found;
    }

    protected void createBranch(String branch) throws Exception {
        git("branch", branch, "develop");
        updateRepo();
    }

    protected void updateRepo() throws Exception {
        onPooledThread(() -> {
            repo.update();
            return null;
        });
    }

    // Records the git-flow commands, whose arguments are the repository and then the branch name
    // (`version` takes the project instead)
    private Gitflow recordingGitflow() {
        return (Gitflow) Proxy.newProxyInstance(Gitflow.class.getClassLoader(), new Class<?>[]{Gitflow.class},
                (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return method.getName().equals("equals") ? proxy == args[0]
                                : method.getName().equals("hashCode") ? (Object) System.identityHashCode(proxy)
                                : "recording Gitflow";
                    }
                    gitflowCommands.add(method.getName() + " " + args[1]);
                    if (args[0] instanceof GitRepository repository) {
                        gitflowRepositories.add(repository);
                    }
                    return gitflowResult;
                });
    }

    // What git answers to `git flow version` when git-flow is not installed
    protected void gitflowIsMissing() {
        gitflowResult = new GitCommandResult(false, 1,
                List.of("git: 'flow' is not a git command. See 'git --help'."), List.of());
    }

    protected void gitflowVersionIs(String version) {
        gitflowResult = new GitCommandResult(false, 0, List.of(), List.of(version));
    }

    protected void git(String... arguments) throws Exception {
        gitIn(root, arguments);
    }

    protected static void gitIn(File directory, String... arguments) throws Exception {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(Arrays.asList(arguments));
        Process process = new ProcessBuilder(command).directory(directory).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(output, 0, process.waitFor());
    }

    // The plugin reads git from background threads only
    protected static <T> T onPooledThread(Callable<T> callable) throws Exception {
        Future<T> future = ApplicationManager.getApplication().executeOnPooledThread(callable);
        return future.get(30, TimeUnit.SECONDS);
    }
}
