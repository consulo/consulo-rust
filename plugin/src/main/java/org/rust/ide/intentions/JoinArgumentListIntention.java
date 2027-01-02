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

public class JoinArgumentListIntention extends JoinListIntentionBase<RsValueArgumentList, RsExpr> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.JoinArgumentListIntention";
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
        return RustLocalize.intentionJoinArgumentListDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionJoinArgumentListBefore(),
            RustLocalize.intentionJoinArgumentListAfter()
        ));
    }

    public JoinArgumentListIntention() {
        super(RsValueArgumentList.class, RsExpr.class,
            RsBundle.message("intention.name.put.arguments.on.one.line"));
    }
}
