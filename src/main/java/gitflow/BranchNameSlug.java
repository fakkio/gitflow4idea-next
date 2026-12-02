package gitflow;

import org.jetbrains.annotations.NotNull;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Turns free text, such as the name of a task, into a branch name without its prefix.
 */
public final class BranchNameSlug {

    private BranchNameSlug() {
    }

    /**
     * @return the words of the text in lower case, joined by dashes; empty when it has no letters or digits
     */
    @NotNull
    public static String of(@NotNull String text) {
        String withoutAccents = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return Normalizer.normalize(withoutAccents, Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}\\p{M}]+", "-")
                .replaceAll("^-|-$", "");
    }
}
