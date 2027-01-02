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
import org.rust.ide.refactoring.RsBaseEditorRefactoringAction;
import org.rust.ide.refactoring.convertStruct.RsConvertToNamedFieldsAction;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;

import java.util.List;

public class ConvertToStructIntention extends RsRefactoringAdaptorIntention {
    @Override
    @Nonnull
    public String getId() {
        return "rust.ConvertToStructIntention";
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
        return RustLocalize.intentionConvertToStructDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionConvertToStructBefore(),
            RustLocalize.intentionConvertToStructAfter()
        ));
    }

    @Override
    public RsBaseEditorRefactoringAction getRefactoringAction() {
        return new RsConvertToNamedFieldsAction();
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.convert.to.struct"));
    }

}
