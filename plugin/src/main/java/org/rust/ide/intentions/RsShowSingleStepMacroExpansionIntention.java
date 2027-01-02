/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.language.Language;
import consulo.language.editor.intention.IntentionExample;
import consulo.localize.LocalizeValue;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import org.rust.RsBundle;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;

import java.util.List;

public class RsShowSingleStepMacroExpansionIntention extends RsShowMacroExpansionIntentionBase {
    @Override
    @Nonnull
    public String getId() {
        return "rust.RsShowSingleStepMacroExpansionIntention";
    }

    @Override
    @Nonnull
    public Language getLanguage() {
        return RsLanguage.INSTANCE;
    }

    @Override
    @Nonnull
    public LocalizeValue[] getGroupPath() {
        return new LocalizeValue[0];
    }

    @Override
    @Nonnull
    public LocalizeValue getDescription() {
        return RustLocalize.intentionRsShowSingleStepMacroExpansionDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionRsShowSingleStepMacroExpansionBefore(),
            RustLocalize.intentionRsShowSingleStepMacroExpansionAfter()
        ));
    }

    @Override
    protected boolean getExpandRecursively() {
        return false;
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.show.single.step.macro.expansion"));
    }
}
