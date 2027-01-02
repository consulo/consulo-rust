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
import org.rust.lang.core.types.ty.Mutability;

import java.util.List;

/**
 * Set reference mutable
 *
 * <pre>
 * &amp;type
 * </pre>
 *
 * to this:
 *
 * <pre>
 * &amp;mut type
 * </pre>
 */
public class SetMutableIntention extends ChangeReferenceMutabilityIntention {
    @Override
    @Nonnull
    public String getId() {
        return "rust.SetMutableIntention";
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
        return RustLocalize.intentionSetMutableDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionSetMutableBefore(),
            RustLocalize.intentionSetMutableAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.set.reference.mutable"));
    }

    @Override
    protected Mutability getNewMutability() {
        return Mutability.MUTABLE;
    }
}
