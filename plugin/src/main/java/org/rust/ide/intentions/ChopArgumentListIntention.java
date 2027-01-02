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
import org.rust.lang.core.psi.RsExpr;
import org.rust.lang.core.psi.RsValueArgumentList;

import java.util.List;

public class ChopArgumentListIntention extends ChopListIntentionBase<RsValueArgumentList, RsExpr> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.ChopArgumentListIntention";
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
        return RustLocalize.intentionChopArgumentListDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionChopArgumentListBefore(),
            RustLocalize.intentionChopArgumentListAfter()
        ));
    }

    public ChopArgumentListIntention() {
        super(RsValueArgumentList.class, RsExpr.class,
            RsBundle.message("intention.name.put.arguments.on.separate.lines"));
    }
}
