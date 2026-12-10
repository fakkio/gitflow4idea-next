package gitflow;

/**
 * A branch prefix, or the version tag prefix, as git-flow sets it up on a repository.
 */
public enum GitflowPrefix {
    FEATURE("feature", "feature/"),
    BUGFIX("bugfix", "bugfix/"),
    RELEASE("release", "release/"),
    HOTFIX("hotfix", "hotfix/"),
    SUPPORT("support", "support/"),
    VERSION_TAG("versiontag", "");

    private final String key;
    private final String builtIn;

    GitflowPrefix(String key, String builtIn) {
        this.key = key;
        this.builtIn = builtIn;
    }

    /** The git config key git-flow stores the prefix under, such as {@code gitflow.prefix.feature}. */
    public String configKey() {
        return "gitflow.prefix." + key;
    }

    /** The value git-flow falls back to when neither the system nor the global git config sets the prefix. */
    public String builtIn() {
        return builtIn;
    }
}
