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

    @Test
    public void restrictsTheDevelopmentBranchWhenALocalBranchRemainsBesidesAProductionBranchOnlyOnOrigin() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("develop"), List.of("main"));

        assertFalse(choices.isDevelopmentFree("main"));
        assertEquals(List.of("develop"), labels(choices.developmentChoices("main")));
        assertEquals("develop", choices.preselectedDevelopment("main").label());
    }

    @Test
    public void leavesTheDevelopmentBranchFreeWithTheOtherExistingBranchesAsSuggestionsWhenNoOtherLocalBranchRemains() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("develop"), List.of("main"));

        assertTrue(choices.isDevelopmentFree("develop"));
        assertEquals(List.of("main (origin)"), labels(choices.developmentChoices("develop")));
    }

    @Test
    public void preselectsDevelopWhenTheDevelopmentBranchIsFreeEvenIfNoSuchBranchExists() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("main"), List.of("release"));

        assertEquals("develop", choices.preselectedDevelopment("main").label());
    }

    @Test
    public void preselectsDevelopOnOriginWhenTheDevelopmentBranchIsFreeAndDevelopIsOnlyOnOrigin() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("main"), List.of("develop"));

        assertEquals("develop (origin)", choices.preselectedDevelopment("main").label());
    }

    @Test
    public void preselectsDevelopBeforeDevDevelopmentAndStagingWhenTheDevelopmentBranchIsRestricted() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("main", "staging", "development", "dev"),
                List.of("develop"));

        assertEquals("develop (origin)", choices.preselectedDevelopment("main").label());
    }

    @Test
    public void preselectsDevBeforeDevelopmentAndStagingWhenTheDevelopmentBranchIsRestricted() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("main", "staging", "development"), List.of("dev"));

        assertEquals("dev (origin)", choices.preselectedDevelopment("main").label());
    }

    @Test
    public void preselectsTheFirstOtherBranchWhenTheRestrictedDevelopmentChoicesHaveNoPreferredName() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("main", "next"), List.of("beta"));

        assertEquals("next", choices.preselectedDevelopment("main").label());
    }

    @Test
    public void restrictsTheDevelopmentBranchToTheLocalAndOriginOnlyBranchesOtherThanTheProductionBranch() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("main", "next"), List.of("main", "beta", "develop"));

        assertFalse(choices.isDevelopmentFree("main"));
        assertEquals(List.of("next", "beta (origin)", "develop (origin)"), labels(choices.developmentChoices("main")));
    }

    @Test
    public void leavesTheDevelopmentBranchFreeInARepositoryWithNoBranches() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of(), List.of());

        assertTrue(choices.isDevelopmentFree("main"));
        assertEquals(List.of("develop"), labels(choices.developmentChoices("main")));
        assertEquals("develop", choices.preselectedDevelopment("main").label());
    }

    @Test
    public void suggestsDevelopFirstWhenTheDevelopmentBranchIsFree() {
        BaseBranchChoices choices = BaseBranchChoices.of(List.of("main"), List.of("release"));

        assertEquals(List.of("develop", "release (origin)"), labels(choices.developmentChoices("main")));
    }

    private static List<String> labels(List<BranchChoice> choices) {
        return choices.stream().map(BranchChoice::label).toList();
    }
}
