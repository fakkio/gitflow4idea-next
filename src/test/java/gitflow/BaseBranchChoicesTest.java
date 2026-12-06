package gitflow;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BaseBranchChoicesTest {

    @Test
    public void offersOnlyTheLocalBranchesForProductionInARepositoryWithBranches() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("main", "feature/x"), List.of());

        assertFalse(choices.isProductionFree());
        assertEquals(List.of("feature/x", "main"), labels(choices.productionChoices()));
    }

    @Test
    public void addsTheBranchesOnlyOnOriginAfterTheLocalOnes() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("develop"), List.of("main", "develop", "hotfix/1"));

        assertEquals(List.of("develop", "hotfix/1 (origin)", "main (origin)"), labels(choices.productionChoices()));
    }

    @Test
    public void leavesTheProductionBranchFreeWithSuggestionsInARepositoryWithNoBranches() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of(), List.of("release"));

        assertTrue(choices.isProductionFree());
        assertEquals(List.of("main", "master", "production"), labels(choices.productionChoices()));
    }

    @Test
    public void preselectsMainBeforeMasterProductionAndTrunkEvenWhenOnlyOnOrigin() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("trunk", "production", "master"), List.of("main"));

        assertEquals("main (origin)", choices.preselectedProduction().label());
    }

    @Test
    public void preselectsTheFirstChoiceWhenNoneHasAPreferredName() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("stable", "alpha"), List.of());

        assertEquals("alpha", choices.preselectedProduction().label());
    }

    @Test
    public void preselectsMainAmongTheSuggestionsInARepositoryWithNoBranches() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of(), List.of());

        assertEquals("main", choices.preselectedProduction().label());
    }

    private static List<String> labels(List<BranchChoice> choices) {
        return choices.stream().map(BranchChoice::label).toList();
    }
}
