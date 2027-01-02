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
import jakarta.annotation.Nullable;
import org.rust.RsBundle;
import org.rust.ide.utils.BooleanExprSimplifier;
import org.rust.ide.utils.PsiModificationUtil;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.RsExpr;
import org.rust.lang.core.psi.ext.impl.PsiElementExt;

import java.util.List;

public class SimplifyBooleanExpressionIntention extends RsElementBaseIntentionAction<RsExpr> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.SimplifyBooleanExpressionIntention";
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
        return RustLocalize.intentionSimplifyBooleanExpressionDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionSimplifyBooleanExpressionBefore(),
            RustLocalize.intentionSimplifyBooleanExpressionAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getText(@Nonnull RsExpr ctx) {
        return LocalizeValue.of(RsBundle.message("intention.name.simplify.boolean.expression"));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.family.name.simplify.boolean.expression"));
    }

    @Nullable
    @Override
    public RsExpr findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        RsExpr expr = PsiElementExt.ancestorStrict(element, RsExpr.class);
        if (expr == null) return null;

        // Walk up ancestors while they are RsExpr
        RsExpr candidate = null;
        PsiElement current = expr;
        while (current instanceof RsExpr) {
            if (BooleanExprSimplifier.canBeSimplified((RsExpr) current)) {
                candidate = (RsExpr) current;
            }
            current = current.getParent();
        }
        if (candidate != null && PsiModificationUtil.canReplace(candidate)) {
            return candidate;
        }
        return null;
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull RsExpr ctx) {
        RsExpr simplified = new BooleanExprSimplifier(project).simplify(ctx);
        if (simplified == null) return;
        ctx.replace(simplified);
    }
}
