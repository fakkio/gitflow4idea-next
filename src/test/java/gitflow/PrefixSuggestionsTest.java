package gitflow;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;

public class PrefixSuggestionsTest {

    @Test
    public void prefillsTheSystemValueBeforeTheGlobalOne() {
        PrefixSuggestions suggestions = PrefixSuggestions.of(
                Map.of("gitflow.prefix.feature", "sys/"),
                Map.of("gitflow.prefix.feature", "glob/"));

        assertEquals("sys/", suggestions.prefill(GitflowPrefix.FEATURE));
    }

    @Test
    public void prefillsTheGlobalValueWhenTheSystemConfigDoesNotSetThePrefix() {
        PrefixSuggestions suggestions = PrefixSuggestions.of(
                Map.of("gitflow.prefix.release", "sys/"),
                Map.of("gitflow.prefix.feature", "feat/"));

        assertEquals("feat/", suggestions.prefill(GitflowPrefix.FEATURE));
    }

    @Test
    public void prefillsAnEmptySystemValueAsSetRatherThanFallingBack() {
        PrefixSuggestions suggestions = PrefixSuggestions.of(
                Map.of("gitflow.prefix.feature", ""),
                Map.of("gitflow.prefix.feature", "feat/"));

        assertEquals("", suggestions.prefill(GitflowPrefix.FEATURE));
    }

    @Test
    public void prefillsTheBuiltInValuesWhenNeitherConfigSetsThePrefixes() {
        PrefixSuggestions suggestions = PrefixSuggestions.of(Map.of(), Map.of());

        assertEquals("feature/", suggestions.prefill(GitflowPrefix.FEATURE));
        assertEquals("bugfix/", suggestions.prefill(GitflowPrefix.BUGFIX));
        assertEquals("release/", suggestions.prefill(GitflowPrefix.RELEASE));
        assertEquals("hotfix/", suggestions.prefill(GitflowPrefix.HOTFIX));
        assertEquals("support/", suggestions.prefill(GitflowPrefix.SUPPORT));
        assertEquals("", suggestions.prefill(GitflowPrefix.VERSION_TAG));
    }
}
