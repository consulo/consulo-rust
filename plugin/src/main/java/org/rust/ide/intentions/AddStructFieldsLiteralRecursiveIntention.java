/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionExample;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import org.rust.RsBundle;
import org.rust.ide.utils.StructFieldsExpander;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.impl.RsPsiFactory;

import java.util.List;

public class AddStructFieldsLiteralRecursiveIntention extends AddStructFieldsLiteralIntention {
    @Override
    @Nonnull
    public String getId() {
        return "rust.AddStructFieldsLiteralRecursiveIntention";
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
        return RustLocalize.intentionAddStructFieldsLiteralRecursiveDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionAddStructFieldsLiteralRecursiveBefore(),
            RustLocalize.intentionAddStructFieldsLiteralRecursiveAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.recursively.replace.with.actual.fields"));
    }

    @Override
    public void invoke(Project project, Editor editor, Context ctx) {
        removeDotsAndBaseStruct(ctx.structLiteral);
        StructFieldsExpander.addMissingFieldsToStructLiteral(new RsPsiFactory(project), editor, ctx.structLiteral, true);
    }
}
