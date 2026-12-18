/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */
package org.rust.ide.actions;

import consulo.application.dumb.DumbAware;
import consulo.ide.setting.ShowSettingsUtil;
import consulo.localize.LocalizeValue;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.ui.ex.action.AnActionEvent;
import consulo.ui.ex.action.LegacyAnAction;
import org.rust.cargo.project.configurable.RustfmtConfigurable;

public class RustfmtEditSettingsAction extends LegacyAnAction implements DumbAware {
    public RustfmtEditSettingsAction(LocalizeValue text) {
        super(text);
    }

    @Override
    public void update(AnActionEvent e) {
        super.update(e);
        e.getPresentation().setEnabledAndVisible(e.getData(consulo.project.Project.KEY) != null);
    }

    @Override
    @RequiredUIAccess
    public void actionPerformed(AnActionEvent e) {
        ShowSettingsUtil.getInstance().showSettingsDialog(e.getData(consulo.project.Project.KEY), RustfmtConfigurable.class);
    }
}
