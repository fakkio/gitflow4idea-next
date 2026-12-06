package gitflow;

import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

/**
 * The base branch names git-flow accepts when a repository is set up, given its branches.
 * <p>
 * Once a repository has a local branch, git-flow only accepts an existing branch as the production branch: a local
 * one, or one on origin that it then creates locally. With no local branch yet it creates whatever it is given.
 */
public final class BaseBranchChoices {

    private static final List<String> PRODUCTION_SUGGESTIONS = List.of("main", "master", "production");
    private static final List<String> PRODUCTION_PRIORITY = List.of("main", "master", "production", "trunk");

    private final boolean productionFree;
    private final List<BranchChoice> productionChoices;

    private BaseBranchChoices(boolean productionFree, List<BranchChoice> productionChoices) {
        this.productionFree = productionFree;
        this.productionChoices = productionChoices;
    }

    /**
     * @param localBranches  the names of the local branches
     * @param originBranches the names of the branches on the origin remote, without the {@code origin/} prefix
     */
    public static BaseBranchChoices of(Collection<String> localBranches, Collection<String> originBranches) {
        if (localBranches.isEmpty()) {
            return new BaseBranchChoices(true, suggestions(PRODUCTION_SUGGESTIONS));
        }
        return new BaseBranchChoices(false, existingBranches(localBranches, originBranches));
    }

    private static List<BranchChoice> suggestions(List<String> names) {
        return names.stream().map(name -> new BranchChoice(name, false)).toList();
    }

    private static List<BranchChoice> existingBranches(Collection<String> localBranches,
                                                       Collection<String> originBranches) {
        Stream<BranchChoice> local = localBranches.stream()
                .sorted()
                .map(name -> new BranchChoice(name, false));
        Stream<BranchChoice> onlyOnOrigin = originBranches.stream()
                .filter(name -> !localBranches.contains(name))
                .sorted()
                .map(name -> new BranchChoice(name, true));
        return Stream.concat(local, onlyOnOrigin).toList();
    }

    /** Whether the production branch can be given any name, rather than picked from {@link #productionChoices()}. */
    public boolean isProductionFree() {
        return productionFree;
    }

    /** The names to pick the production branch from; when it is free, only suggestions. */
    public List<BranchChoice> productionChoices() {
        return productionChoices;
    }

    /** The production branch to select at first: main, master, production, trunk, else the first choice. */
    public BranchChoice preselectedProduction() {
        for (String preferred : PRODUCTION_PRIORITY) {
            for (BranchChoice choice : productionChoices) {
                if (choice.name().equals(preferred)) {
                    return choice;
                }
            }
        }
        return productionChoices.get(0);
    }
}
