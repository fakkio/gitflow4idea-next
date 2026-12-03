package gitflow.ui;

import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.tasks.LocalTask;
import com.intellij.tasks.impl.LocalTaskImpl;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.ServiceContainerUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.util.ui.UIUtil;
import git4idea.commands.GitCommandResult;
import git4idea.repo.GitRepository;
import git4idea.repo.GitRepositoryImpl;
import gitflow.Gitflow;
import gitflow.GitflowBranchUtilManager;
import gitflow.GitflowState;

import javax.swing.JCheckBox;
import javax.swing.JComponent;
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
public class GitflowCloseTaskPanelTest extends BasePlatformTestCase {

    private static final String TASK_ID = "PROJ-1";
    private static final String CUSTOM_MESSAGE_OPTION = "HOTFIX_customHotfixCommitMessage_text";
    private static final String DONT_TAG_OPTION = "HOTFIX_dontTag_active";

    private final List<String> gitflowCommands = Collections.synchronizedList(new ArrayList<>());
    private volatile GitCommandResult gitflowResult = new GitCommandResult(false, 0, List.of(), List.of());
    private File root;
    private GitRepository repo;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        root = FileUtil.createTempDirectory("gitflow", null);
        git("init", "-q");
        git("symbolic-ref", "HEAD", "refs/heads/master");
        git("-c", "user.name=test", "-c", "user.email=test@example.com",
                "commit", "-q", "--allow-empty", "--no-gpg-sign", "-m", "initial");
        git("branch", "develop");
        git("config", "gitflow.branch.master", "master");
        git("config", "gitflow.branch.develop", "develop");
        for (String type : List.of("feature", "release", "hotfix", "bugfix", "support")) {
            git("config", "gitflow.prefix." + type, type + "/");
        }
        git("config", "gitflow.prefix.versiontag", "v");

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
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            PropertiesComponent.getInstance(getProject()).unsetValue(CUSTOM_MESSAGE_OPTION);
            PropertiesComponent.getInstance(getProject()).unsetValue(DONT_TAG_OPTION);
            Disposer.dispose(repo);
            FileUtil.delete(root);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    public void testOffersToFinishTheLinkedFeature() throws Exception {
        linkTaskTo("feature/one");
        createBranch("feature/one");

        assertEquals(List.of("finish feature"), offeredBy(closeTaskPanel()));
    }

    public void testOffersToFinishTheLinkedHotfix() throws Exception {
        linkTaskTo("hotfix/one");
        createBranch("hotfix/one");

        assertEquals(List.of("finish hotfix"), offeredBy(closeTaskPanel()));
    }

    public void testOffersToFinishTheLinkedBugfix() throws Exception {
        linkTaskTo("bugfix/one");
        createBranch("bugfix/one");

        assertEquals(List.of("finish bugfix"), offeredBy(closeTaskPanel()));
    }

    public void testOffersNothingWhenTheTaskHasNoLink() throws Exception {
        createBranch("feature/one");

        assertEquals(List.of(), offeredBy(closeTaskPanel()));
    }

    public void testOffersNothingWhenTheLinkedBranchDoesNotExist() throws Exception {
        linkTaskTo("feature/one");

        assertEquals(List.of(), offeredBy(closeTaskPanel()));
    }

    public void testOffersNothingWhenTheLinkedBranchWasDeletedOutsideTheDialog() throws Exception {
        linkTaskTo("feature/one");
        createBranch("feature/one");
        git("branch", "-D", "feature/one");
        updateRepo();

        assertEquals(List.of(), offeredBy(closeTaskPanel()));
    }

    public void testOffersNothingWhenTheLinkedBranchIsOnlyOnTheRemote() throws Exception {
        linkTaskTo("feature/one");
        git("remote", "add", "origin", "https://example.com/repo.git");
        git("update-ref", "refs/remotes/origin/feature/one", "develop");
        updateRepo();
        assertNotNull(repo.getBranches().findRemoteBranch("origin/feature/one"));

        assertEquals(List.of(), offeredBy(closeTaskPanel()));
    }

    // As with a "keep branch" option on
    public void testOffersToFinishAgainWhenASuccessfulFinishKeptTheBranch() throws Exception {
        assertOffersToFinishAgainAfter(new GitCommandResult(false, 0, List.of(), List.of()));
    }

    public void testOffersToFinishAgainWhenTheFinishFailed() throws Exception {
        assertOffersToFinishAgainAfter(new GitCommandResult(false, 1, List.of("Fatal: some error"), List.of()));
    }

    public void testRunsNoGitflowCommandWhenTheLinkedBranchDoesNotExist() throws Exception {
        linkTaskTo("feature/one");
        GitflowCloseTaskPanel panel = closeTaskPanel();

        confirmWithTicked(panel, "finish feature");

        assertEquals(List.of(), gitflowCommands);
    }

    // Also the case of a branch name edited in Open Task: it is not the one suggested from the task
    public void testPrefillsTheTagMessageWithTheNameOfTheLinkedHotfix() throws Exception {
        linkTaskTo("hotfix/qa-hotfix");
        createBranch("hotfix/qa-hotfix");

        assertEquals("Tagging hotfix qa-hotfix", tagMessageField(closeTaskPanel()).getText());
    }

    public void testLeavesACustomTagMessageWithoutTheNameAsItIs() throws Exception {
        PropertiesComponent.getInstance(getProject()).setValue(CUSTOM_MESSAGE_OPTION, "A custom message");
        linkTaskTo("hotfix/qa-hotfix");
        createBranch("hotfix/qa-hotfix");

        assertEquals("A custom message", tagMessageField(closeTaskPanel()).getText());
    }

    public void testLeavesTheTagMessageEmptyAndDisabledWhenHotfixesAreNotTagged() throws Exception {
        PropertiesComponent.getInstance(getProject()).setValue(DONT_TAG_OPTION, true);
        linkTaskTo("hotfix/qa-hotfix");
        createBranch("hotfix/qa-hotfix");

        JTextField field = tagMessageField(closeTaskPanel());

        assertEquals("", field.getText());
        assertFalse(field.isEnabled());
    }

    private void assertOffersToFinishAgainAfter(GitCommandResult finishResult) throws Exception {
        gitflowResult = finishResult;
        linkTaskTo("feature/one");
        createBranch("feature/one");
        confirmWithTicked(closeTaskPanel(), "finish feature");
        assertEquals(List.of("finishFeature one"), gitflowCommands);
        updateRepo();

        assertEquals(List.of("finish feature"), offeredBy(closeTaskPanel()));
    }

    private void linkTaskTo(String branch) {
        ApplicationManager.getApplication().getService(GitflowState.class).setTaskBranch(TASK_ID, branch);
    }

    private void createBranch(String branch) throws Exception {
        git("branch", branch, "develop");
        updateRepo();
    }

    private void updateRepo() throws Exception {
        onPooledThread(() -> {
            repo.update();
            return null;
        });
    }

    private GitflowCloseTaskPanel closeTaskPanel() {
        LocalTask task = new LocalTaskImpl(TASK_ID, "Some task");
        return new GitflowCloseTaskPanel(getProject(), task, repo);
    }

    private static List<String> offeredBy(GitflowCloseTaskPanel panel) {
        JComponent component = panel.getPanel();
        List<String> offered = new ArrayList<>();
        for (JCheckBox checkBox : UIUtil.findComponentsOfType(component, JCheckBox.class)) {
            boolean visible = true;
            for (java.awt.Component c = checkBox; c != null; c = c.getParent()) {
                visible &= c.isVisible();
            }
            if (visible) {
                offered.add(checkBox.getText());
            }
        }
        return offered;
    }

    private static JTextField tagMessageField(GitflowCloseTaskPanel panel) {
        List<JTextField> fields = UIUtil.findComponentsOfType(panel.getPanel(), JTextField.class);
        assertEquals(1, fields.size());
        return fields.get(0);
    }

    private static void confirmWithTicked(GitflowCloseTaskPanel panel, String option) {
        for (JCheckBox checkBox : UIUtil.findComponentsOfType(panel.getPanel(), JCheckBox.class)) {
            checkBox.setSelected(checkBox.getText().equals(option));
        }
        panel.commit();
        PlatformTestUtil.waitForAllBackgroundActivityToCalmDown();
    }

    // Records the finish commands, whose arguments are the repository and then the branch name
    private Gitflow recordingGitflow() {
        return (Gitflow) Proxy.newProxyInstance(Gitflow.class.getClassLoader(), new Class<?>[]{Gitflow.class},
                (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return method.getName().equals("equals") ? proxy == args[0]
                                : method.getName().equals("hashCode") ? (Object) System.identityHashCode(proxy)
                                : "recording Gitflow";
                    }
                    gitflowCommands.add(method.getName() + " " + args[1]);
                    return gitflowResult;
                });
    }

    private void git(String... arguments) throws Exception {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(Arrays.asList(arguments));
        Process process = new ProcessBuilder(command).directory(root).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(output, 0, process.waitFor());
    }

    // The plugin reads git from background threads only
    private static <T> T onPooledThread(Callable<T> callable) throws Exception {
        Future<T> future = ApplicationManager.getApplication().executeOnPooledThread(callable);
        return future.get(30, TimeUnit.SECONDS);
    }
}
