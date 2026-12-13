package gitflow.actions;

import com.intellij.execution.process.ProcessOutputTypes;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GitflowErrorsListenerTest {

    private final GitflowErrorsListener listener = new GitflowErrorsListener(null);

    @Test
    public void seesAMergeConflictReportedByGitflowAvh() {
        listener.onLineAvailable("There were merge conflicts.", ProcessOutputTypes.STDERR);

        assertTrue(listener.hasMergeError);
    }

    @Test
    public void seesAMergeConflictReportedByGitflowNext() {
        listener.onLineAvailable("Merge conflict detected while finishing release/1.0", ProcessOutputTypes.STDERR);

        assertTrue(listener.hasMergeError);
    }

    @Test
    public void seesNoMergeConflictInAnOrdinaryLine() {
        listener.onLineAvailable("Successfully finished branch 'release/1.0'", ProcessOutputTypes.STDOUT);

        assertFalse(listener.hasMergeError);
    }
}
