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
import org.rust.lang.core.psi.RsBlockFields;
import org.rust.lang.core.psi.RsNamedFieldDecl;

import java.util.List;

public class JoinFieldListIntention extends JoinListIntentionBase<RsBlockFields, RsNamedFieldDecl> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.JoinFieldListIntention";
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
        return RustLocalize.intentionJoinFieldListDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionJoinFieldListBefore(),
            RustLocalize.intentionJoinFieldListAfter()
        ));
    }

    public JoinFieldListIntention() {
        super(RsBlockFields.class, RsNamedFieldDecl.class,
            RsBundle.message("intention.name.put.fields.on.one.line"),
            " ", " ");
    }
}
