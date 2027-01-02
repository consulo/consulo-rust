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
import org.rust.ide.utils.PsiModificationUtil;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.RsCallExpr;
import org.rust.lang.core.psi.RsExpr;
import org.rust.lang.core.psi.RsPathExpr;
import org.rust.lang.core.psi.ext.RsFieldsOwner;
import org.rust.lang.core.psi.ext.impl.PsiElementExt;

import java.util.List;

public class UnwrapConstructorIntention extends RsElementBaseIntentionAction<UnwrapConstructorIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.UnwrapConstructorIntention";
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
        return RustLocalize.intentionUnwrapConstructorDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionUnwrapConstructorBefore(),
            RustLocalize.intentionUnwrapConstructorAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.family.name.unwrap.enum.or.tuple.struct.constructor.from.expression"));
    }

    public static class Context {
        private final RsCallExpr myCall;
        private final RsExpr myArgument;

        public Context(@Nonnull RsCallExpr call, @Nonnull RsExpr argument) {
            myCall = call;
            myArgument = argument;
        }

        @Nonnull
        public RsCallExpr getCall() {
            return myCall;
        }

        @Nonnull
        public RsExpr getArgument() {
            return myArgument;
        }
    }

    @Override
    public LocalizeValue getText(Context ctx) {
        return LocalizeValue.of(RsBundle.message("intention.name.unwrap.from.expression", ctx.getCall().getExpr().getText()));
    }

    @Nullable
    @Override
    public Context findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        RsCallExpr call = PsiElementExt.ancestorStrict(element, RsCallExpr.class);
        if (call == null) return null;
        List<RsExpr> exprList = call.getValueArgumentList().getExprList();
        if (exprList.size() != 1) return null;
        RsExpr argument = exprList.get(0);

        RsExpr expr = call.getExpr();
        if (!(expr instanceof RsPathExpr)) return null;
        RsPathExpr pathExpr = (RsPathExpr) expr;
        PsiElement resolved = pathExpr.getPath().getReference() != null ? pathExpr.getPath().getReference().resolve() : null;
        if (!(resolved instanceof RsFieldsOwner)) return null;

        if (!PsiModificationUtil.canReplace(call)) return null;

        return new Context(call, argument);
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        ctx.getCall().replace(ctx.getArgument());
    }
}
