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
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.impl.RsPsiJavaUtil;
import org.rust.lang.core.psi.impl.*;

import java.util.List;

public class AddStructFieldsPatIntention extends RsElementBaseIntentionAction<AddStructFieldsPatIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.AddStructFieldsPatIntention";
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
        return RustLocalize.intentionAddStructFieldsPatDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionAddStructFieldsPatBefore(),
            RustLocalize.intentionAddStructFieldsPatAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.replace.with.actual.fields"));
    }

    public static class Context {
        public final RsPat structPat;

        public Context(RsPat structPat) {
            this.structPat = structPat;
        }
    }

    @Override
    public Context findApplicableContext(Project project, Editor editor, PsiElement element) {
        if (RsPsiJavaUtil.elementType(element) != RsElementTypes.DOTDOT) return null;
        PsiElement context = element.getContext();
        if (!(context instanceof RsPatRest)) return null;
        PsiElement pat = context.getContext();
        if (!(pat instanceof RsPatStruct) && !(pat instanceof RsPatTupleStruct)) return null;
        if (!PsiModificationUtil.canReplace(pat)) return null;
        return new Context((RsPat) pat);
    }

    @Override
    public void invoke(Project project, Editor editor, Context ctx) {
        RsPsiFactory factory = new RsPsiFactory(project);
        RsPat structPat = ctx.structPat;
        if (structPat instanceof RsPatStruct) {
            StructFieldsExpander.expandStructFields(factory, (RsPatStruct) structPat);
        } else if (structPat instanceof RsPatTupleStruct) {
            StructFieldsExpander.expandTupleStructFields(factory, editor, (RsPatTupleStruct) structPat);
        }
    }
}
