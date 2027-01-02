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
 * Set reference immutable
 *
 * <pre>
 * &amp;mut type
 * </pre>
 *
 * to this:
 *
 * <pre>
 * &amp;type
 * </pre>
 */
public class SetImmutableIntention extends ChangeReferenceMutabilityIntention {
    @Override
    @Nonnull
    public String getId() {
        return "rust.SetImmutableIntention";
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
        return RustLocalize.intentionSetImmutableDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionSetImmutableBefore(),
            RustLocalize.intentionSetImmutableAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.set.reference.immutable"));
    }

    @Override
    protected Mutability getNewMutability() {
        return Mutability.IMMUTABLE;
    }
}
