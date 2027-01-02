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
import org.rust.ide.refactoring.extractStructFields.RsExtractStructFieldsAction;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;

import java.util.List;

public class ExtractStructFieldsIntention extends RsRefactoringAdaptorIntention {
    @Override
    @Nonnull
    public String getId() {
        return "rust.ExtractStructFieldsIntention";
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
        return RustLocalize.intentionExtractStructFieldsDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionExtractStructFieldsBefore(),
            RustLocalize.intentionExtractStructFieldsAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("action.Rust.RsExtractStructFields.intention.text"));
    }

    @Override
    public RsBaseEditorRefactoringAction getRefactoringAction() {
        return new RsExtractStructFieldsAction();
    }
}
