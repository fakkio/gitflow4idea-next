package gitflow;

/**
 * A name offered for a base branch in the init dialog.
 *
 * @param name         the branch name given to git-flow
 * @param onlyOnOrigin whether the branch exists only on the origin remote, so git-flow creates it locally
 */
public record BranchChoice(String name, boolean onlyOnOrigin) {

    /** What the dialog shows: the name, followed by {@code (origin)} for a branch only on origin. */
    public String label() {
        return onlyOnOrigin ? name + " (origin)" : name;
    }

    @Override
    public String toString() {
        return label();
    }
}
