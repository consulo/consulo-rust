/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.folding;

import consulo.annotation.component.ExtensionImpl;
import consulo.configurable.ApplicationConfigurable;
import consulo.configurable.SimpleConfigurableByProperties;
import consulo.disposer.Disposable;
import consulo.localize.LocalizeValue;
import consulo.rust.localize.RustLocalize;
import consulo.ui.CheckBox;
import consulo.ui.Component;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.ui.layout.VerticalLayout;
import jakarta.inject.Inject;
import jakarta.inject.Provider;

@ExtensionImpl
public class RsCodeFoldingOptionsProvider extends SimpleConfigurableByProperties implements ApplicationConfigurable {
    private final Provider<RsCodeFoldingSettings> mySettings;

    @Inject
    public RsCodeFoldingOptionsProvider(Provider<RsCodeFoldingSettings> settings) {
        mySettings = settings;
    }

    @Override
    public String getId() {
        return "editor.preferences.folding.rust";
    }

    @Override
    public String getParentId() {
        return "editor.preferences.folding";
    }

    @Override
    public LocalizeValue getDisplayName() {
        return RustLocalize.settingsRustFoldingTitle();
    }

    @Override
    @RequiredUIAccess
    protected Component createLayout(PropertyBuilder propertyBuilder, Disposable uiDisposable) {
        RsCodeFoldingSettings settings = mySettings.get();

        VerticalLayout layout = VerticalLayout.create();

        CheckBox oneLineMethods = CheckBox.create(RustLocalize.settingsRustFoldingOneLineMethodsCheckbox());
        propertyBuilder.add(oneLineMethods, settings::getCollapsibleOneLineMethods, settings::setCollapsibleOneLineMethods);
        layout.add(oneLineMethods);

        return layout;
    }
}
