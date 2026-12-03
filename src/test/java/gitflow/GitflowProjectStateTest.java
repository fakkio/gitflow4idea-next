package gitflow;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.io.FileUtil;
import com.intellij.testFramework.PlatformTestUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.nio.file.Files;
import java.nio.file.Path;

public class GitflowProjectStateTest extends BasePlatformTestCase {

    public void testKeepsTheLinksInTheWorkspaceFileWhenTheProjectIsReopened() throws Exception {
        Path directory = FileUtil.createTempDirectory("project", null).toPath();
        Project project = PlatformTestUtil.loadAndOpenProject(directory, getTestRootDisposable());
        stateOf(project).setTaskBranch("LOCAL-00001", "feature/one");
        stateOf(project).setTaskBranch("LOCAL-00002", "hotfix/two");

        PlatformTestUtil.saveProject(project, true);
        PlatformTestUtil.forceCloseProjectWithoutSaving(project);
        assertTrue(Files.readString(directory.resolve(".idea/workspace.xml")).contains("feature/one"));
        Project reopened = PlatformTestUtil.loadAndOpenProject(directory, getTestRootDisposable());

        assertEquals("feature/one", stateOf(reopened).getTaskBranch("LOCAL-00001"));
        assertEquals("hotfix/two", stateOf(reopened).getTaskBranch("LOCAL-00002"));
        assertNull(stateOf(reopened).getTaskBranch("LOCAL-00003"));
    }

    private static GitflowProjectState stateOf(Project project) {
        return project.getService(GitflowProjectState.class);
    }
}
