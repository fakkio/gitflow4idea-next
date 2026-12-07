package gitflow;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The base branch names git-flow accepts when a repository is set up, given its branches.
 * <p>
 * Once a repository has a local branch, git-flow only accepts an existing branch as the production branch: a local
 * one, or one on origin that it then creates locally. With no local branch yet it creates whatever it is given.
 * <p>
 * The development branch follows the same rule once the production branch is set aside, counting a production branch
 * only on origin as local: if another local branch remains, git-flow only accepts an existing branch; otherwise it
 * creates whatever it is given.
 */
public final class BaseBranchChoices {

    private static final List<String> PRODUCTION_SUGGESTIONS = List.of("main", "master", "production");
    private static final List<String> PRODUCTION_PRIORITY = List.of("main", "master", "production", "trunk");
    private static final String DEVELOPMENT_SUGGESTION = "develop";
    private static final List<String> DEVELOPMENT_PRIORITY = List.of("develop", "dev", "development", "staging");

    private final boolean productionFree;
    private final List<BranchChoice> productionChoices;
    private final List<BranchChoice> existingBranches;

    private BaseBranchChoices(boolean productionFree, List<BranchChoice> productionChoices,
                              List<BranchChoice> existingBranches) {
        this.productionFree = productionFree;
        this.productionChoices = productionChoices;
        this.existingBranches = existingBranches;
    }

    /**
     * @param localBranches  the names of the local branches
     * @param originBranches the names of the branches on the origin remote, without the {@code origin/} prefix
     */
    public static BaseBranchChoices of(Collection<String> localBranches, Collection<String> originBranches) {
        List<BranchChoice> existing = existingBranches(localBranches, originBranches);
        if (localBranches.isEmpty()) {
            return new BaseBranchChoices(true, suggestions(PRODUCTION_SUGGESTIONS), existing);
        }
        return new BaseBranchChoices(false, existing, existing);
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
        return preferred(PRODUCTION_PRIORITY, productionChoices).orElse(productionChoices.get(0));
    }

    /**
     * Whether the development branch can be given any name, rather than picked from
     * {@link #developmentChoices(String)}: no local branch remains besides the production branch.
     *
     * @param production the name of the chosen production branch
     */
    public boolean isDevelopmentFree(String production) {
        return existingBranchesOtherThan(production).stream().allMatch(BranchChoice::onlyOnOrigin);
    }

    /**
     * The existing branches other than the production branch, to pick the development branch from. When it is free,
     * only suggestions, led by develop unless that is the production branch.
     *
     * @param production the name of the chosen production branch
     */
    public List<BranchChoice> developmentChoices(String production) {
        List<BranchChoice> others = existingBranchesOtherThan(production);
        if (!isDevelopmentFree(production) || production.equals(DEVELOPMENT_SUGGESTION)
                || preferred(List.of(DEVELOPMENT_SUGGESTION), others).isPresent()) {
            return others;
        }
        return Stream.concat(Stream.of(new BranchChoice(DEVELOPMENT_SUGGESTION, false)), others.stream()).toList();
    }

    /**
     * The development branch to select at first: develop when it is free; otherwise develop, dev, development,
     * staging, else the first choice.
     *
     * @param production the name of the chosen production branch
     */
    public BranchChoice preselectedDevelopment(String production) {
        List<BranchChoice> choices = developmentChoices(production);
        if (isDevelopmentFree(production)) {
            return preferred(List.of(DEVELOPMENT_SUGGESTION), choices)
                    .orElse(new BranchChoice(DEVELOPMENT_SUGGESTION, false));
        }
        return preferred(DEVELOPMENT_PRIORITY, choices).orElse(choices.get(0));
    }

    private List<BranchChoice> existingBranchesOtherThan(String production) {
        return existingBranches.stream().filter(choice -> !choice.name().equals(production)).toList();
    }

    /** The first of the choices named after the earliest of the preferred names. */
    private static Optional<BranchChoice> preferred(List<String> priority, List<BranchChoice> choices) {
        for (String preferred : priority) {
            for (BranchChoice choice : choices) {
                if (choice.name().equals(preferred)) {
                    return Optional.of(choice);
                }
            }
        }
        return Optional.empty();
    }
}
