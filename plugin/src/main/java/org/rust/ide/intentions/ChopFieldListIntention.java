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

public class ChopFieldListIntention extends ChopListIntentionBase<RsBlockFields, RsNamedFieldDecl> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.ChopFieldListIntention";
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
        return RustLocalize.intentionChopFieldListDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionChopFieldListBefore(),
            RustLocalize.intentionChopFieldListAfter()
        ));
    }

    public ChopFieldListIntention() {
        super(RsBlockFields.class, RsNamedFieldDecl.class,
            RsBundle.message("intention.name.put.fields.on.separate.lines"));
    }
}
