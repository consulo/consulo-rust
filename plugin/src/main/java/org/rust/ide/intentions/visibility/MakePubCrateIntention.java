/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions.visibility;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionExample;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.ext.RsVisibility;
import org.rust.lang.core.psi.ext.RsVisibilityOwner;

import java.util.List;

public class MakePubCrateIntention extends ChangeVisibilityIntention {
    @Override
    @Nonnull
    public String getId() {
        return "rust.MakePubCrateIntention";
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
        return RustLocalize.intentionMakePubCrateDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionMakePubCrateBefore(),
            RustLocalize.intentionMakePubCrateAfter()
        ));
    }

    @Nonnull
    @Override
    public String getVisibility() {
        return "pub(crate)";
    }

    @Override
    public boolean isApplicable(@Nonnull RsVisibilityOwner element) {
        RsVisibility visibility = element.getVisibility();
        if (visibility instanceof RsVisibility.Restricted) {
            return ((RsVisibility.Restricted) visibility).getInMod() != element.getCrateRoot();
        }
        return true;
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        makePublic(ctx.getElement(), true);
    }
}
