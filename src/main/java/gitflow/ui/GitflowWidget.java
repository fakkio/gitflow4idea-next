/*
 * Copyright 2000-2010 JetBrains s.r.o.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package gitflow.ui;

import com.intellij.ide.BrowserUtil;
import com.intellij.ide.DataManager;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys;
import com.intellij.openapi.actionSystem.impl.SimpleDataContext;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.util.Computable;
import com.intellij.openapi.fileEditor.FileEditor;
import com.intellij.openapi.fileEditor.FileEditorManagerEvent;
import com.intellij.openapi.fileEditor.FileEditorManagerListener;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.MessageDialogBuilder;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.ui.popup.JBPopup;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.openapi.wm.IdeFocusManager;
import com.intellij.openapi.wm.StatusBar;
import com.intellij.openapi.wm.StatusBarWidget;
import com.intellij.openapi.wm.WindowManager;
import com.intellij.openapi.wm.impl.status.EditorBasedWidget;
import com.intellij.ui.awt.RelativePoint;
import com.intellij.util.Consumer;
import com.intellij.util.messages.MessageBusConnection;
import com.intellij.openapi.vcs.VcsRoot;
import com.intellij.openapi.vcs.ProjectLevelVcsManager;

import git4idea.GitBranch;
import gitflow.*;
import gitflow.actions.GitflowPopupGroup;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JFrame;

import git4idea.GitUtil;
import git4idea.branch.GitBranchUtil;
import git4idea.repo.GitRepository;
import git4idea.repo.GitRepositoryChangeListener;
import git4idea.repo.GitRepositoryManager;
import git4idea.ui.branch.GitBranchWidget;
import git4idea.GitVcs;

/**
 * Status bar widget which displays actions for git flow
 *
 * @author Kirill Likhodedov, Opher Vishnia, Alexander von Bremen-Kühne
 */
public class GitflowWidget extends GitBranchWidget implements GitRepositoryChangeListener, StatusBarWidget.TextPresentation {
    private volatile String myText = "";
    private volatile String myTooltip = "";

    private final Project project;
    private final AtomicBoolean refreshRunning = new AtomicBoolean();
    private final AtomicBoolean refreshRequested = new AtomicBoolean();

    public GitflowWidget(@NotNull Project project) {
        super(project);
        this.project = project;
        MessageBusConnection connection = project.getMessageBus().connect(this);
        connection.subscribe(GitRepository.GIT_REPO_CHANGE, this);
        // The parent widget redraws on a selection change, but this widget's text and tooltip are its own
        connection.subscribe(FileEditorManagerListener.FILE_EDITOR_MANAGER, new FileEditorManagerListener() {
            @Override
            public void selectionChanged(@NotNull FileEditorManagerEvent event) {
                selectedEditorChanged();
            }
        });
    }

    @Override
    public StatusBarWidget copy() {
        return new GitBranchWidget(getProject());
    }

    @NotNull
    @Override
    public String ID() {
        return getWidgetID();
    }

    @Override
    public WidgetPresentation getPresentation() {
        return this;
    }

    @Override
    public void repositoryChanged(@NotNull GitRepository repository) {
        if (project.isDisposed()) {
            return;
        }
        initVersionCheck();
        updateAsync();
    }

    @Override
    public @Nullable JBPopup getPopup() {
        Project project = IDEAUtils.getActiveProject();

        if (project == null) {
            return null;
        }
        Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (focusOwner == null) {
            IdeFocusManager focusManager = IdeFocusManager.getInstance(project);
            Window frame = focusManager.getLastFocusedIdeWindow();
            if (frame != null) {
                focusOwner = focusManager.getLastFocusedFor(frame);
            }
        }

        DataContext dataContext = DataManager.getInstance().getDataContext(focusOwner);
        FileEditor editor = PlatformCoreDataKeys.FILE_EDITOR.getData(dataContext);
        GitRepository repo = CurrentRepository.find(project, CommonDataKeys.VIRTUAL_FILE.getData(dataContext),
                editor == null ? null : editor.getFile());
        if (repo == null) {
            return null;
        }

        // Built at each opening, not at the last refresh. No advanced features in the status-bar widget.
        GitflowPopupGroup popupGroup = new GitflowPopupGroup(project, false, repo);
        return JBPopupFactory.getInstance().createActionGroupPopup("Gitflow Actions", popupGroup.getActionGroup(), dataContext,
                JBPopupFactory.ActionSelectionAid.MNEMONICS, false, null, -1, null, null);
    }

    @NotNull
    @Override
    public String getSelectedValue() {
        GitflowVersionTester versionTester = versionTester();
        if (versionTester == null) {
            return "";
        }
        if (versionTester.isMissing()) {
            return "Git Flow Not Found";
        }
        if (versionTester.hasVersionBeenTested() && !versionTester.isSupportedVersion()) {
            return "Unsupported Git Flow Version";
        }
        return myText;
    }

    @Override
    public String getTooltipText() {
        if (versionTester() == null) {
            return "";
        }
        if (!getIsSupportedVersion()) {
            return "Click for details";
        }
        return myTooltip;
    }

    @NotNull
    @Override
    public Consumer<MouseEvent> getClickConsumer() {
        return mouseEvent -> showPopup(popup -> {
            final Dimension dimension = popup.getContent().getPreferredSize();
            final Point at = new Point(0, -dimension.height);
            popup.show(new RelativePoint(mouseEvent.getComponent(), at));
        });
    }

    /**
     * Hands the action popup to {@code show}, or tells the user why there is none: with an unsupported
     * or missing git-flow, a dialog is shown instead; without a Git repository, a warning.
     */
    void showPopup(@NotNull Consumer<JBPopup> show) {
        if (project.isDisposed()) {
            return;
        }
        if (GitRepositoryManager.getInstance(project).getRepositories().isEmpty()) {
            NotifyUtil.notifyWarning(project, "Gitflow",
                    "This project has no Git repository: the Gitflow actions need one.");
            return;
        }
        if (!getIsSupportedVersion()) {
            showGitflowUnavailableDialog();
            return;
        }
        JBPopup popup = getPopup();
        if (popup != null) {
            show.consume(popup);
        }
    }

    private void showGitflowUnavailableDialog() {
        boolean missing = GitflowVersionTester.forProject(project).isMissing();
        MessageDialogBuilder.YesNo builder = MessageDialogBuilder.yesNo(
                missing ? "Git Flow not found" : "Unsupported Git Flow version",
                (missing ? "The Git Flow CLI was not found.\n\n"
                        : "The Git Flow CLI version installed isn't supported.\n\n") +
                "Supported implementations:\n" +
                "• git-flow (AVH Edition)\n" +
                "• git-flow-next\n" +
                "• gitflow-cjs\n\n" +
                "Please install one of the above.")
                .yesText("More information (open browser)")
                .noText("Close");
        if (builder.ask(getProject())) {
            BrowserUtil.browse("https://github.com/fakkio/gitflow4idea-next/blob/main/GITFLOW_VERSION.md");
        }
    }

    /**
     * Re-reads the gitflow config in the background, then refreshes the widget on the EDT.
     * Refreshes requested while one is running are merged into a single follow-up run.
     */
    public void updateAsync() {
        refreshRequested.set(true);
        if (!refreshRunning.compareAndSet(false, true)) {
            return;
        }

        ApplicationManager.getApplication().executeOnPooledThread(() -> {
            try {
                while (refreshRequested.getAndSet(false)) {
                    Project project = getProject();
                    if (project == null || project.isDisposed()) {
                        return;
                    }

                    //repopulate the branchUtil (runs git: never on the EDT)
                    GitflowBranchUtilManager.update(project);

                    ApplicationManager.getApplication().invokeLater(() -> {
                        update();
                        redraw();
                    }, project.getDisposed());
                }
            } finally {
                refreshRunning.set(false);
                // A request that arrived after the last check would otherwise be lost
                if (refreshRequested.get()) {
                    updateAsync();
                }
            }
        });
    }

    private void selectedEditorChanged() {
        // The refresh loads the gitflow state of every repository: git runs only for one not loaded yet
        boolean loaded = update();
        if (!loaded) {
            updateAsync();
        }
        redraw();
    }

    private void redraw() {
        if (myStatusBar != null) {
            myStatusBar.updateWidget(ID());
        }
    }

    /**
     * Sets the text and tooltip for the repository of the selected editor, from the gitflow state already loaded.
     *
     * @return false if that repository's gitflow state is not loaded yet; true otherwise, also when there is
     * nothing to show
     */
    private boolean update() {
        Project project = getProject();

        if (project == null || project.isDisposed()) {
            emptyTextAndTooltip();
            return true;
        }

        GitRepository repo = CurrentRepository.ofSelectedEditor(project);
        if (repo == null) { // the file is not under version control => display nothing
            emptyTextAndTooltip();
            return true;
        }

        GitflowBranchUtil gitflowBranchUtil = GitflowBranchUtilManager.getBranchUtil(repo);
        if (gitflowBranchUtil == null) { // not loaded yet: the background refresh will update the widget
            emptyTextAndTooltip();
            return false;
        }
        boolean hasGitflow = gitflowBranchUtil.hasGitflow();

        myText = hasGitflow ? "Gitflow" : "No Gitflow";
        myTooltip = getDisplayableBranchTooltip(repo);
        return true;
    }

    private void emptyTextAndTooltip() {
        myText = "";
        myTooltip = "";
    }

    @NotNull
    private static String getDisplayableBranchTooltip(GitRepository repo) {
        String text = GitBranchUtil.getDisplayableBranchText(repo);
        if (!GitUtil.justOneGitRepository(repo.getProject())) {
            return text + "\n" + "Root: " + repo.getRoot().getName();
        }
        return text;
    }

    @NotNull
    private static String getWidgetID() {
        return GitflowWidget.class.getName();
    }

    /**
     * This method looks up the widget instance for a specific project
     *
     * @param project The project for which the widget instance should be looked up
     * @return The widget instance for the provided project or null if no instance is available
     */
    @Nullable
    public static GitflowWidget findWidgetInstance(@Nullable Project project) {
        if (project != null) {
            StatusBar statusBar = WindowManager.getInstance().getStatusBar(project);

            if (statusBar != null) {
                StatusBarWidget possibleWidget = statusBar.getWidget(getWidgetID());
                if (possibleWidget instanceof GitflowWidget)
                    return (GitflowWidget) possibleWidget;
            }
        }

        return null;
    }

    /**
     * Shows the action popup of this widget in the center of the provided frame. If there are no
     * actions available for this widget, the popup will not be shown.
     *
     * @param frame The frame that will be used for display
     */
    public void showPopupInCenterOf(@NotNull JFrame frame) {
        update();
        showPopup(popup -> popup.showInCenterOf(frame));
    }

    @NotNull
    @Override
    public String getText() {
        return getSelectedValue();
    }

    @Override
    public float getAlignment() {
        return 0;
    }

    public boolean getIsSupportedVersion(){
        GitflowVersionTester versionTester = versionTester();
        return versionTester != null && versionTester.hasVersionBeenTested() && versionTester.isSupportedVersion();
    }

    public boolean getHasVersionBeenTested(){
        GitflowVersionTester versionTester = versionTester();
        return versionTester != null && versionTester.hasVersionBeenTested();
    }

    /**
     * @return the project's git-flow version check, or null once the project is closed: the status bar can
     * redraw the widget once more after that, and the project's services are gone by then
     */
    @Nullable
    private GitflowVersionTester versionTester() {
        return project.isDisposed() ? null : GitflowVersionTester.forProject(project);
    }

    private void initVersionCheck(){
        // Looked up here, as the project can be closed before the thread reads it
        GitflowVersionTester versionTester = versionTester();
        if (versionTester == null) {
            return;
        }

        // init the gitflow cli version check in a new thread and not on the EDT
        String version = versionTester.getVersion();
        if (version == null) {
            final Runnable runnable = new Runnable() {
                @Override
                public void run() {
                    // The project is not disposed while the read action runs
                    boolean gitRoot = ApplicationManager.getApplication().runReadAction((Computable<Boolean>) () -> {
                        if (project.isDisposed()) {
                            return false;
                        }
                        VcsRoot[] vcsRoots = ProjectLevelVcsManager.getInstance(project).getAllVcsRoots();
                        return vcsRoots.length > 0 && vcsRoots[0].getVcs() instanceof GitVcs;
                    });
                    if (gitRoot) {
                        versionTester.init();
                        // show the outcome of the check without waiting for the next refresh
                        ApplicationManager.getApplication().invokeLater(() -> redraw(), project.getDisposed());
                    }

                }
            };
            new Thread(runnable).start();
        }
    }

}
