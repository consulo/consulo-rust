/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import org.rust.RsBundle;
import org.rust.ide.utils.PsiModificationUtil;
import org.rust.ide.utils.StructFieldsExpander;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.RsElementTypes;
import org.rust.lang.core.psi.RsStructLiteral;
import org.rust.lang.core.psi.RsStructLiteralBody;
import org.rust.lang.core.psi.ext.impl.RsPsiJavaUtil;
import org.rust.lang.core.psi.impl.RsPsiFactory;

import java.util.List;

public class AddStructFieldsLiteralIntention extends RsElementBaseIntentionAction<AddStructFieldsLiteralIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.AddStructFieldsLiteralIntention";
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
        return RustLocalize.intentionAddStructFieldsLiteralDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionAddStructFieldsLiteralBefore(),
            RustLocalize.intentionAddStructFieldsLiteralAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.replace.with.actual.fields"));
    }

    public static class Context {
        public final RsStructLiteral structLiteral;

        public Context(RsStructLiteral structLiteral) {
            this.structLiteral = structLiteral;
        }
    }

    @Override
    public Context findApplicableContext(Project project, Editor editor, PsiElement element) {
        boolean isAppropriate = RsPsiJavaUtil.elementType(element) == RsElementTypes.DOTDOT
            && element.getContext() != null
            && element.getContext().getContext() instanceof RsStructLiteral;
        if (!isAppropriate) return null;
        if (!PsiModificationUtil.canReplace(element)) return null;
        return new Context((RsStructLiteral) element.getContext().getParent());
    }

    @Override
    public void invoke(Project project, Editor editor, Context ctx) {
        RsStructLiteral structLiteral = ctx.structLiteral;
        removeDotsAndBaseStruct(structLiteral);
        StructFieldsExpander.addMissingFieldsToStructLiteral(new RsPsiFactory(project), editor, structLiteral, false);
    }

    protected void removeDotsAndBaseStruct(RsStructLiteral structLiteral) {
        RsStructLiteralBody structLiteralBody = structLiteral.getStructLiteralBody();
        PsiElement dotdot = structLiteralBody.getDotdot();
        if (dotdot != null) {
            PsiElement nextSibling = RsPsiJavaUtil.getNextNonCommentSibling(dotdot);
            if (nextSibling != null) nextSibling.delete();
            dotdot.delete();
        }
    }
}
