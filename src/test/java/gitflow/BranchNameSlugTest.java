package gitflow;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class BranchNameSlugTest {

    @Test
    public void joinsTheWordsWithDashesInLowerCase() {
        assertEquals("old-link", BranchNameSlug.of("Old link"));
    }

    @Test
    public void replacesWhateverIsNotALetterOrADigit() {
        assertEquals("fix-a-b-v2-0", BranchNameSlug.of("  Fix: a/b (v2.0)!  "));
    }

    @Test
    public void dropsTheAccentsOfLatinLetters() {
        assertEquals("perche-no", BranchNameSlug.of("Perché no"));
    }

    @Test
    public void keepsTheLettersOfOtherAlphabets() {
        assertEquals("修正-한글", BranchNameSlug.of("修正 한글"));
    }

    @Test
    public void isEmptyWhenThereIsNothingToKeep() {
        assertEquals("", BranchNameSlug.of("?!"));
    }
}
