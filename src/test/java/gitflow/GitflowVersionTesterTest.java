package gitflow;

import gitflow.ui.GitflowTaskPanelTestCase;

public class GitflowVersionTesterTest extends GitflowTaskPanelTestCase {

    public void testNothingIsKnownBeforeTheFirstCheck() {
        GitflowVersionTester tester = GitflowVersionTester.forProject(getProject());

        assertFalse(tester.isMissing());
        assertFalse(tester.hasVersionBeenTested());
        assertFalse(tester.isSupportedVersion());
    }

    // A failure logged as an error would also fail the test
    public void testAFailedCheckMeansGitflowIsMissing() {
        gitflowIsMissing();

        GitflowVersionTester tester = GitflowVersionTester.forProject(getProject());
        tester.init();

        assertTrue(tester.isMissing());
        assertNull(tester.getVersion());
    }

    // git-flow installed while the IDE is open
    public void testAVersionReadAfterAFailedCheckReplacesTheMissingOutcome() {
        GitflowVersionTester tester = GitflowVersionTester.forProject(getProject());
        gitflowIsMissing();
        tester.init();

        gitflowVersionIs("1.12.3 (AVH Edition)");
        tester.init();

        assertFalse(tester.isMissing());
        assertEquals("1.12.3 (AVH Edition)", tester.getVersion());
        assertTrue(tester.isSupportedVersion());
    }
}
