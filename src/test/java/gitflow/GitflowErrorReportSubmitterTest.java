package gitflow;

import com.intellij.notification.Notification;
import com.intellij.notification.NotificationType;
import com.intellij.notification.Notifications;
import com.intellij.openapi.diagnostic.ErrorReportSubmitter;
import com.intellij.openapi.diagnostic.IdeaLoggingEvent;
import com.intellij.openapi.diagnostic.SubmittedReportInfo;
import com.intellij.openapi.extensions.ExtensionPointName;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import org.jetbrains.annotations.NotNull;

import javax.swing.JPanel;
import java.awt.datatransfer.DataFlavor;
import java.util.ArrayList;
import java.util.List;

public class GitflowErrorReportSubmitterTest extends BasePlatformTestCase {

    private static final ExtensionPointName<ErrorReportSubmitter> ERROR_HANDLERS =
            ExtensionPointName.create("com.intellij.errorHandler");

    private final List<String> openedUrls = new ArrayList<>();
    private final List<SubmittedReportInfo> reports = new ArrayList<>();

    public void testOpensTheNewIssuePageAndReportsANewIssue() {
        GitflowErrorReportSubmitter submitter = submitterWhoseBrowser(true);

        boolean accepted = submitter.submit(new IdeaLoggingEvent[]{event()}, "It broke", new JPanel(), reports::add);

        assertTrue(accepted);
        assertEquals(1, openedUrls.size());
        String url = openedUrls.get(0);
        assertTrue(url, url.startsWith("https://github.com/fakkio/gitflow4idea-next/issues/new?"));
        assertTrue(url, url.contains(submitter.getPluginDescriptor().getVersion()));
        assertEquals(SubmittedReportInfo.SubmissionStatus.NEW_ISSUE, reports.get(0).getStatus());
    }

    public void testCopiesTheIssueToTheClipboardAndSaysSoInTheProjectWhenNoBrowserOpens() throws Exception {
        List<Notification> notifications = new ArrayList<>();
        getProject().getMessageBus().connect(getTestRootDisposable())
                .subscribe(Notifications.TOPIC, new Notifications() {
                    @Override
                    public void notify(@NotNull Notification notification) {
                        notifications.add(notification);
                    }
                });
        GitflowErrorReportSubmitter submitter = submitterWhoseBrowser(false);

        boolean accepted = submitter.submit(new IdeaLoggingEvent[]{event()}, "It broke", new JPanel(), reports::add);

        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue();

        assertTrue(accepted);
        String clipboard = (String) CopyPasteManager.getInstance().getContents(DataFlavor.stringFlavor);
        assertNotNull(clipboard);
        assertTrue(clipboard, clipboard.contains("It broke"));
        assertTrue(clipboard, clipboard.contains("java.lang.IllegalStateException: Boom"));
        assertTrue(clipboard, clipboard.contains(submitter.getPluginDescriptor().getVersion()));
        assertEquals(1, notifications.size());
        assertEquals(NotificationType.WARNING, notifications.get(0).getType());
        assertTrue(notifications.get(0).getContent(), notifications.get(0).getContent().contains("clipboard"));
        assertEquals(SubmittedReportInfo.SubmissionStatus.FAILED, reports.get(0).getStatus());
    }

    /** A submitter for the plugin registered as its error handler, with a browser that opens or not. */
    private GitflowErrorReportSubmitter submitterWhoseBrowser(boolean opens) {
        ErrorReportSubmitter registered = ERROR_HANDLERS.getExtensionList().stream()
                .filter(GitflowErrorReportSubmitter.class::isInstance)
                .findFirst()
                .orElseThrow(() -> new AssertionError("GitflowErrorReportSubmitter is not registered"));
        GitflowErrorReportSubmitter submitter = new GitflowErrorReportSubmitter(url -> {
            openedUrls.add(url);
            return opens;
        });
        submitter.setPluginDescriptor(registered.getPluginDescriptor());
        return submitter;
    }

    private static IdeaLoggingEvent event() {
        return new IdeaLoggingEvent("", new IllegalStateException("Boom"));
    }
}
