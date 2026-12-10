package gitflow.ui;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.ui.ValidationInfo;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.ui.CollectionComboBoxModel;
import gitflow.BaseBranchChoices;
import gitflow.BranchChoice;
import gitflow.GitflowInitOptions;
import gitflow.GitflowPrefix;
import gitflow.PrefixSuggestions;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * @author Andreas Vogler (Andreas.Vogler@geneon.de)
 */

public class GitflowInitOptionsDialog extends DialogWrapper {
    private JPanel contentPane;
    private JCheckBox useNonDefaultConfigurationCheckBox;

    private JComboBox<BranchChoice> productionBranchComboBox;
    private JComboBox<BranchChoice> developmentBranchComboBox;
    private JTextField featurePrefixTextField;
    private JTextField releasePrefixTextField;
    private JTextField hotfixPrefixTextField;
    private JTextField supportPrefixTextField;
    private JTextField versionPrefixTextField;
    private JTextField bugfixPrefixTextField;

    private final BaseBranchChoices baseBranchChoices;
    private final PrefixSuggestions prefixSuggestions;
    /** The production branch the development choices were last computed for. */
    private String developmentChoicesProduction;

    /**
     * @param originBranches    the names of the branches on the origin remote, without the {@code origin/} prefix
     * @param prefixSuggestions the prefixes git-flow would suggest, prefilled in both configurations
     */
    public GitflowInitOptionsDialog(Project project, List<String> localBranches, List<String> originBranches,
                                    PrefixSuggestions prefixSuggestions) {
        super(project);
        baseBranchChoices = BaseBranchChoices.of(localBranches, originBranches);
        this.prefixSuggestions = prefixSuggestions;

        setTitle("Options for gitflow init");
        setLocalBranchesComboBox(false);
        prefillPrefixes();

        init();
        productionBranchComboBox.addActionListener(e -> {
            // Fired on every selection, even of the same branch: keep the development pick unless it changed
            if (!selectedChoice(productionBranchComboBox).name().equals(developmentChoicesProduction)) {
                updateDevelopmentChoices();
            }
        });
        useNonDefaultConfigurationCheckBox.addItemListener(new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                enableFields(e.getStateChange()==ItemEvent.SELECTED);
            }
        });
    }

    private void setLocalBranchesComboBox(boolean custom){
        if (custom){
            // Only the names git-flow accepts: existing branches, or any name in a repository with no branches
            productionBranchComboBox.setModel(new CollectionComboBoxModel<>(new ArrayList<>(baseBranchChoices.productionChoices())));
            productionBranchComboBox.setEditable(baseBranchChoices.isProductionFree());
            productionBranchComboBox.setSelectedItem(baseBranchChoices.preselectedProduction());
            updateDevelopmentChoices();
        } else {
            // The base branches the custom configuration preselects, set up as they are
            BranchChoice production = baseBranchChoices.preselectedProduction();
            BranchChoice development = baseBranchChoices.preselectedDevelopment(production.name());
            productionBranchComboBox.setModel(new CollectionComboBoxModel<>(Collections.singletonList(production)));
            productionBranchComboBox.setEditable(false);
            developmentBranchComboBox.setModel(new CollectionComboBoxModel<>(Collections.singletonList(development)));
            developmentBranchComboBox.setEditable(false);
        }
    }

    /** Prefills the prefixes git-flow would suggest: as they are set up by the default configuration, or to start from. */
    private void prefillPrefixes() {
        featurePrefixTextField.setText(prefixSuggestions.prefill(GitflowPrefix.FEATURE));
        bugfixPrefixTextField.setText(prefixSuggestions.prefill(GitflowPrefix.BUGFIX));
        releasePrefixTextField.setText(prefixSuggestions.prefill(GitflowPrefix.RELEASE));
        hotfixPrefixTextField.setText(prefixSuggestions.prefill(GitflowPrefix.HOTFIX));
        supportPrefixTextField.setText(prefixSuggestions.prefill(GitflowPrefix.SUPPORT));
        versionPrefixTextField.setText(prefixSuggestions.prefill(GitflowPrefix.VERSION_TAG));
    }

    /**
     * Only the development branch names git-flow accepts with the chosen production branch: existing branches, or any
     * name when no other local branch remains.
     */
    private void updateDevelopmentChoices() {
        if (!useNonDefaultConfiguration()) {
            return;
        }
        String production = selectedChoice(productionBranchComboBox).name();
        developmentChoicesProduction = production;
        developmentBranchComboBox.setModel(new CollectionComboBoxModel<>(new ArrayList<>(baseBranchChoices.developmentChoices(production))));
        developmentBranchComboBox.setEditable(baseBranchChoices.isDevelopmentFree(production));
        developmentBranchComboBox.setSelectedItem(baseBranchChoices.preselectedDevelopment(production));
    }

    private void enableFields(boolean enable) {
        setLocalBranchesComboBox(enable);
        if (!enable) {
            // Back to the default configuration: drop the prefixes typed in the custom one
            prefillPrefixes();
        }

        productionBranchComboBox.setEnabled(enable);
        developmentBranchComboBox.setEnabled(enable);
        featurePrefixTextField.setEnabled(enable);
        releasePrefixTextField.setEnabled(enable);
        hotfixPrefixTextField.setEnabled(enable);
        supportPrefixTextField.setEnabled(enable);
        bugfixPrefixTextField.setEnabled(enable);
        versionPrefixTextField.setEnabled(enable);
    }

    public boolean useNonDefaultConfiguration()
    {
        return useNonDefaultConfigurationCheckBox.isSelected();
    }

    public GitflowInitOptions getOptions()
    {
        GitflowInitOptions options = new GitflowInitOptions();

        BranchChoice production = selectedChoice(productionBranchComboBox);
        options.setProductionBranch(production.name());
        options.setProductionBranchOnlyOnOrigin(production.onlyOnOrigin());
        BranchChoice development = selectedChoice(developmentBranchComboBox);
        options.setDevelopmentBranch(development.name());
        options.setDevelopmentBranchOnlyOnOrigin(development.onlyOnOrigin());
        options.setFeaturePrefix(featurePrefixTextField.getText());
        options.setReleasePrefix(releasePrefixTextField.getText());
        options.setHotfixPrefix(hotfixPrefixTextField.getText());
        options.setBugfixPrefix(bugfixPrefixTextField.getText());
        options.setSupportPrefix(supportPrefixTextField.getText());
        options.setVersionPrefix(versionPrefixTextField.getText());

        return options;
    }

    /**
     * The branch to give git-flow: a choice from the list, or the name typed when the field is free, taken as the
     * listed choice of that name if there is one.
     */
    private static BranchChoice selectedChoice(JComboBox<BranchChoice> comboBox) {
        Object selected = comboBox.getSelectedItem();
        if (selected instanceof BranchChoice choice) {
            return choice;
        }
        String name = Objects.toString(selected, "").trim();
        for (int i = 0; i < comboBox.getItemCount(); i++) {
            BranchChoice choice = comboBox.getItemAt(i);
            if (choice.name().equals(name)) {
                return choice;
            }
        }
        return new BranchChoice(name, false);
    }

    @Nullable
    @Override
    protected ValidationInfo doValidate() {
        String message = "Please fill all branch names and prefixes";

        if(useNonDefaultConfiguration()) {
            if(selectedChoice(productionBranchComboBox).name().equals(selectedChoice(developmentBranchComboBox).name())) {
                return new ValidationInfo("Production and development branch must be distinct branches", developmentBranchComboBox);
            }
            if (StringUtil.isEmptyOrSpaces(featurePrefixTextField.getText())) {
                return new ValidationInfo(message, featurePrefixTextField);
            }
            if (StringUtil.isEmptyOrSpaces(releasePrefixTextField.getText())) {
                return new ValidationInfo(message, releasePrefixTextField);
            }
            if (StringUtil.isEmptyOrSpaces(hotfixPrefixTextField.getText())) {
                return new ValidationInfo(message, hotfixPrefixTextField);
            }
            if (StringUtil.isEmptyOrSpaces(supportPrefixTextField.getText())) {
                return new ValidationInfo(message, supportPrefixTextField);
            }
            if (StringUtil.isEmptyOrSpaces(bugfixPrefixTextField.getText())) {
                return new ValidationInfo(message, bugfixPrefixTextField);
            }
        }

        return null;
    }

    @Nullable
    @Override
    protected JComponent createCenterPanel() {
        return contentPane;
    }
}
