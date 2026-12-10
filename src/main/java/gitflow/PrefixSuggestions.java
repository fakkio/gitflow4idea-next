package gitflow;

import java.util.Map;

/**
 * The prefixes git-flow would suggest when it sets up a repository, which the init dialog prefills.
 */
public final class PrefixSuggestions {

    private final Map<String, String> system;
    private final Map<String, String> global;

    private PrefixSuggestions(Map<String, String> system, Map<String, String> global) {
        this.system = system;
        this.global = global;
    }

    /**
     * @param system the {@code gitflow.prefix.*} values of the system git config, by config key
     * @param global the {@code gitflow.prefix.*} values of the global git config, by config key
     */
    public static PrefixSuggestions of(Map<String, String> system, Map<String, String> global) {
        return new PrefixSuggestions(Map.copyOf(system), Map.copyOf(global));
    }

    /** The value to prefill for the prefix. */
    public String prefill(GitflowPrefix prefix) {
        String key = prefix.configKey();
        if (system.containsKey(key)) {
            return system.get(key);
        }
        return global.getOrDefault(key, prefix.builtIn());
    }
}
