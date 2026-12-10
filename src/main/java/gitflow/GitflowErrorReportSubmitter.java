package gitflow;

import com.intellij.ide.BrowserUtil;
import com.intellij.ide.DataManager;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.application.ApplicationInfo;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.diagnostic.ErrorReportSubmitter;
import com.intellij.openapi.diagnostic.IdeaLoggingEvent;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.diagnostic.SubmittedReportInfo;
import com.intellij.openapi.diagnostic.SubmittedReportInfo.SubmissionStatus;
import com.intellij.openapi.extensions.PluginDescriptor;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectManager;
import com.intellij.util.Consumer;
import gitflow.ui.NotifyUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.Component;
import java.awt.Desktop;
import java.awt.datatransfer.StringSelection;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Enables "Report and Clear All" in the IDE Internal Errors dialog for the plugin's errors: it opens a new GitHub
 * issue in the browser with the error filled in, for the user to review and submit. Nothing is sent from the IDE.
 * When no browser opens, the issue text goes to the clipboard instead.
 */
public final class GitflowErrorReportSubmitter extends ErrorReportSubmitter {

    private static final Logger LOG = Logger.getInstance(GitflowErrorReportSubmitter.class);

    /** Opens a URL in the browser, telling whether it could. */
    private final Predicate<String> opensInBrowser;

    public GitflowErrorReportSubmitter() {
        this(GitflowErrorReportSubmitter::browse);
    }

    GitflowErrorReportSubmitter(Predicate<String> opensInBrowser) {
        this.opensInBrowser = opensInBrowser;
    }

    @Override
    public @NotNull String getReportActionText() {
        return "Open an Issue on GitHub";
    }

    @Override
    public @NotNull String getPrivacyNoticeText() {
        return "Opens a new GitHub issue in the browser with the error filled in. "
                + "Nothing is sent until you submit the issue there.";
    }

    @Override
    public boolean submit(IdeaLoggingEvent @NotNull [] events,
                          @Nullable String additionalInfo,
                          @NotNull Component parentComponent,
                          @NotNull Consumer<? super SubmittedReportInfo> consumer) {
        GitflowErrorReport report = new GitflowErrorReport(environment(), additionalInfo, stackTraces(events),
                redaction());
        if (opensInBrowser.test(report.newIssueUrl())) {
            consumer.consume(new SubmittedReportInfo(SubmissionStatus.NEW_ISSUE));
        } else {
            CopyPasteManager.getInstance().setContents(new StringSelection(report.text()));
            // The error dialog is modal: a balloon shown while it is open never appears, so wait for it to close,
            // and show it in the dialog's project.
            Project project = CommonDataKeys.PROJECT.getData(
                    DataManager.getInstance().getDataContext(parentComponent));
            ApplicationManager.getApplication().invokeLater(() -> NotifyUtil.notifyWarning(project,
                    "Could not open the browser",
                    "The issue text was copied to the clipboard: paste it into a new issue at "
                            + GitflowErrorReport.NEW_ISSUE_URL), ModalityState.nonModal());
            consumer.consume(new SubmittedReportInfo(SubmissionStatus.FAILED));
        }
        return true;
    }

    private GitflowErrorReport.Environment environment() {
        PluginDescriptor plugin = getPluginDescriptor();
        ApplicationInfo ide = ApplicationInfo.getInstance();
        return new GitflowErrorReport.Environment(
                plugin == null ? "unknown" : plugin.getVersion(),
                ide.getFullApplicationName() + " (build " + ide.getBuild().asString() + ")",
                System.getProperty("os.name") + " " + System.getProperty("os.version")
                        + " (" + System.getProperty("os.arch") + ")");
    }

    /** Each event's stack trace, after the message it was logged with when the trace does not repeat it. */
    private static List<String> stackTraces(IdeaLoggingEvent[] events) {
        return Arrays.stream(events).map(event -> {
            String message = Objects.requireNonNullElse(event.getMessage(), "").strip();
            String trace = Objects.requireNonNullElse(event.getThrowableText(), "").strip();
            return message.isEmpty() || trace.contains(message) ? trace : message + "\n" + trace;
        }).toList();
    }

    private static ErrorReportRedaction redaction() {
        Project[] projects = ProjectManager.getInstance().getOpenProjects();
        return ErrorReportRedaction.of(
                System.getProperty("user.home", ""),
                Arrays.stream(projects).map(Project::getBasePath).filter(Objects::nonNull).toList(),
                Arrays.stream(projects).map(Project::getName).toList());
    }

    /**
     * Opens the URL with the IDE's browser launcher. When the launcher fails it shows its own error and does not
     * tell, so the browser is taken as unavailable up front when Java cannot open one: without a desktop, as in a
     * remote development backend, or on a Linux desktop Java does not support.
     */
    private static boolean browse(String url) {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            return false;
        }
        try {
            BrowserUtil.browse(url);
            return true;
        } catch (RuntimeException e) {
            LOG.warn("Could not open the browser on the new GitHub issue", e);
            return false;
        }
    }
}
