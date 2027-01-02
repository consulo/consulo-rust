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
import org.rust.ide.intentions.util.macros.InvokeInside;
import org.rust.ide.utils.PsiInsertionPlace;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.impl.RsPsiJavaUtil;
import org.rust.lang.core.psi.impl.*;

import java.util.List;

public class AddElseIntention extends RsElementBaseIntentionAction<PsiInsertionPlace> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.AddElseIntention";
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
        return RustLocalize.intentionAddElseDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionAddElseBefore(),
            RustLocalize.intentionAddElseAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.add.else.branch.to.this.if.statement"));
    }

    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    @Override
    public PsiInsertionPlace findApplicableContext(Project project, Editor editor, PsiElement element) {
        RsIfExpr ifExpr = RsPsiJavaUtil.ancestorStrict(element, RsIfExpr.class);
        if (ifExpr == null) return null;
        if (ifExpr.getElseBranch() != null) return null;
        RsBlock block = ifExpr.getBlock();
        if (block == null) return null;
        PsiElement rbrace = block.getRbrace();
        if (rbrace == null) return null;
        PsiElement lbrace = block.getLbrace();
        if (lbrace == null) return null;
        if (element.getTextRange().getStartOffset() >= lbrace.getTextRange().getEndOffset() && element != rbrace) return null;
        return PsiInsertionPlace.after(block);
    }

    @Override
    public void invoke(Project project, Editor editor, PsiInsertionPlace ctx) {
        RsIfExpr newIfExpr = (RsIfExpr) new RsPsiFactory(project).createExpression("if a {} else {}");
        PsiElement insertedElseBlock = ctx.insert(newIfExpr.getElseBranch());
        RsElseBranch elseBranch = ((RsIfExpr) insertedElseBlock.getParent()).getElseBranch();
        PsiElement elseBlock = elseBranch != null ? elseBranch.getBlock() : null;
        if (elseBlock == null) return;
        int elseBlockOffset = elseBlock.getTextOffset();
        org.rust.openapiext.ui.Editor.moveCaretToOffset(editor, insertedElseBlock, elseBlockOffset + 1);
    }
}
