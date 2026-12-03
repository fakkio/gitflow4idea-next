package gitflow;

import com.intellij.openapi.util.JDOMUtil;
import com.intellij.util.xmlb.XmlSerializer;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class GitflowStateTest {

    // As 0.9.8 serializes it: users already have this inside GitflowState.xml.
    private static final String SAVED_BY_0_9_8 =
            "<GitflowState>\n" +
            "  <option name=\"taskBranches\">\n" +
            "    <map>\n" +
            "      <entry key=\"PROJ-1\" value=\"feature/PROJ-1\" />\n" +
            "    </map>\n" +
            "  </option>\n" +
            "</GitflowState>";

    @Test
    public void findsTheBranchOfATaskSavedByAnEarlierVersion() throws Exception {
        GitflowState state = new GitflowState();

        state.loadState(XmlSerializer.deserialize(JDOMUtil.load(SAVED_BY_0_9_8), GitflowState.class));

        assertEquals("feature/PROJ-1", state.getTaskBranch("PROJ-1"));
        assertNull(state.getTaskBranch("PROJ-2"));
    }

    @Test
    public void findsTheBranchOfATaskWithoutIssueTrackers() throws Exception {
        Class<?> stateClass = new NoIssueTrackersClassLoader().loadClass("gitflow.GitflowState");
        Object state = stateClass.getConstructor().newInstance();
        Object saved = XmlSerializer.deserialize(JDOMUtil.load(SAVED_BY_0_9_8), stateClass);

        stateClass.getMethod("loadState", stateClass).invoke(state, saved);

        assertEquals("feature/PROJ-1", stateClass.getMethod("getTaskBranch", String.class).invoke(state, "PROJ-1"));
    }

    @Test
    public void remembersTheBranchOfATaskInAProjectWithoutIssueTrackers() throws Exception {
        Class<?> stateClass = new NoIssueTrackersClassLoader().loadClass("gitflow.GitflowProjectState");
        Object saved = stateClass.getConstructor().newInstance();
        Object state = stateClass.getConstructor().newInstance();

        stateClass.getMethod("setTaskBranch", String.class, String.class).invoke(saved, "PROJ-1", "feature/PROJ-1");
        Object links = stateClass.getMethod("getState").invoke(saved);
        stateClass.getMethod("loadState", links.getClass()).invoke(state, links);

        assertEquals("feature/PROJ-1", stateClass.getMethod("getTaskBranch", String.class).invoke(state, "PROJ-1"));
    }

    /** Loads the plugin's classes as an IDE without the Issue Trackers plugin does: no com.intellij.tasks classes. */
    private static class NoIssueTrackersClassLoader extends ClassLoader {

        NoIssueTrackersClassLoader() {
            super(GitflowStateTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (name.startsWith("com.intellij.tasks.")) {
                throw new ClassNotFoundException(name);
            }
            if (!name.startsWith("gitflow.")) {
                return super.loadClass(name, resolve);
            }
            Class<?> loaded = findLoadedClass(name);
            return loaded != null ? loaded : definePluginClass(name);
        }

        private Class<?> definePluginClass(String name) throws ClassNotFoundException {
            try (InputStream in = getResourceAsStream(name.replace('.', '/') + ".class")) {
                if (in == null) {
                    throw new ClassNotFoundException(name);
                }
                byte[] bytes = in.readAllBytes();
                return defineClass(name, bytes, 0, bytes.length);
            } catch (IOException e) {
                throw new ClassNotFoundException(name, e);
            }
        }
    }
}
