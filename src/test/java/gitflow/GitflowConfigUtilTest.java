package gitflow;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class GitflowConfigUtilTest {

    private final GitflowConfigUtil config = new GitflowConfigUtil(null, null);

    /** The output of {@code git config --null --get-regexp}: each entry is the key, a newline and the value, ended by a NUL. */
    private static String output(String... keysAndValues) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            out.append(keysAndValues[i]).append('\n').append(keysAndValues[i + 1]).append('\u0000');
        }
        return out.toString();
    }

    @Test
    public void readsTheBaseBranchesAndPrefixesOfAnAvhConfig() {
        config.readFrom(output(
                "gitflow.branch.master", "main",
                "gitflow.branch.develop", "develop",
                "gitflow.prefix.feature", "feature/",
                "gitflow.prefix.bugfix", "bugfix/",
                "gitflow.prefix.release", "release/",
                "gitflow.prefix.hotfix", "hotfix/",
                "gitflow.prefix.support", "support/",
                "gitflow.prefix.versiontag", "v"), List.of("main", "develop"));

        assertEquals("main", config.masterBranch);
        assertEquals("develop", config.developBranch);
        assertEquals("feature/", config.featurePrefix);
        assertEquals("bugfix/", config.bugfixPrefix);
        assertEquals("release/", config.releasePrefix);
        assertEquals("hotfix/", config.hotfixPrefix);
        assertEquals("support/", config.supportPrefix);
        assertEquals("v", config.versiontagPrefix);
    }

    @Test
    public void readsTheBaseBranchesAndPrefixesOfAGitflowNextConfig() {
        config.readFrom(output(
                "gitflow.branch.Prod/Main.type", "base",
                "gitflow.branch.Dev.type", "base",
                "gitflow.branch.Dev.parent", "Prod/Main",
                "gitflow.branch.feature.type", "topic",
                "gitflow.branch.feature.prefix", "feat/",
                "gitflow.branch.bugfix.prefix", "fix/",
                "gitflow.branch.release.prefix", "rel/",
                "gitflow.branch.hotfix.prefix", "hot/",
                "gitflow.branch.support.prefix", "sup/"), List.of("Dev", "Prod/Main", "feat/x"));

        assertEquals("Prod/Main", config.masterBranch);
        assertEquals("Dev", config.developBranch);
        assertEquals("feat/", config.featurePrefix);
        assertEquals("fix/", config.bugfixPrefix);
        assertEquals("rel/", config.releasePrefix);
        assertEquals("hot/", config.hotfixPrefix);
        assertEquals("sup/", config.supportPrefix);
        assertNull(config.versiontagPrefix);
    }

    @Test
    public void takesAKeyListedWithoutAValueAsMissing() {
        // git lists such a key alone, with no newline before the NUL
        config.readFrom("gitflow.prefix.feature\u0000" + output("gitflow.branch.feature.prefix", "feat/"), List.of());

        assertEquals("feat/", config.featurePrefix);
    }

    @Test
    public void keepsAnEmptyValueAsSet() {
        config.readFrom(output(
                "gitflow.prefix.versiontag", "",
                "gitflow.prefix.feature", "",
                "gitflow.branch.feature.prefix", "feat/"), List.of());

        assertEquals("", config.versiontagPrefix);
        assertEquals("", config.featurePrefix);
    }

    @Test
    public void takesTheLastValueOfAKeyListedMoreThanOnce() {
        config.readFrom(output(
                "gitflow.branch.develop", "dev",
                "gitflow.branch.develop", "develop"), List.of());

        assertEquals("develop", config.developBranch);
    }

    @Test
    public void takesAKeyWhoseLastListingHasNoValueAsMissing() {
        config.readFrom(output("gitflow.prefix.versiontag", "v") + "gitflow.prefix.versiontag\u0000", List.of());

        assertNull(config.versiontagPrefix);
    }

    @Test
    public void leavesEveryFieldUnsetWithoutAGitflowConfig() {
        config.readFrom("", List.of("main"));

        assertNull(config.masterBranch);
        assertNull(config.developBranch);
        assertNull(config.featurePrefix);
        assertNull(config.versiontagPrefix);
    }

    @Test
    public void fallsBackToTheAvhBaseBranchesWhenGitflowNextNamesOnlyProduction() {
        config.readFrom(output(
                "gitflow.branch.prod.type", "base",
                "gitflow.branch.master", "main",
                "gitflow.branch.develop", "develop"), List.of("prod", "main", "develop"));

        assertEquals("main", config.masterBranch);
        assertEquals("develop", config.developBranch);
    }

    @Test
    public void looksBranchesUpWithTheirExactCase() {
        config.readFrom(output(
                "gitflow.branch.Main.type", "base",
                "gitflow.branch.Develop.type", "base",
                "gitflow.branch.Develop.parent", "Main"), List.of("main", "develop"));

        assertNull(config.masterBranch);
        assertNull(config.developBranch);
    }
}
