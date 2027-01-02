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
import org.rust.ide.intentions.util.macros.InvokeInside;
import org.rust.ide.utils.PsiModificationUtil;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.impl.PsiElementExt;
import org.rust.lang.core.psi.ext.impl.RsBlockExprUtil;
import org.rust.lang.core.psi.ext.impl.RsBlockUtil;
import org.rust.lang.core.psi.ext.impl.RsFunctionUtil;
import org.rust.lang.core.psi.ext.impl.RsStmtUtil;
import org.rust.lang.core.psi.impl.*;
import org.rust.lang.core.types.RsTypesUtil;
import org.rust.lang.core.types.infer.TypeInference;
import org.rust.lang.core.types.ty.TyUnit;
import org.rust.openapiext.ui.EditorExt;

import java.util.List;

public class UnwrapSingleExprIntention extends RsElementBaseIntentionAction<UnwrapSingleExprIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.UnwrapSingleExprIntention";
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
        return RustLocalize.intentionUnwrapSingleExprDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionUnwrapSingleExprBefore(),
            RustLocalize.intentionUnwrapSingleExprAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.remove.braces.from.single.expression"));
    }

    @Nonnull
    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    public static class Context {
        private final RsBlockExpr myBlockExpr;
        private final RsExpr myExpr;

        public Context(@Nonnull RsBlockExpr blockExpr, @Nonnull RsExpr expr) {
            myBlockExpr = blockExpr;
            myExpr = expr;
        }

        @Nonnull
        public RsBlockExpr getBlockExpr() {
            return myBlockExpr;
        }

        @Nonnull
        public RsExpr getExpr() {
            return myExpr;
        }
    }

    @Override
    public LocalizeValue getText(Context ctx) {
        RsExprStmt statement = (RsExprStmt) RsBlockUtil.singleStmt(ctx.getBlockExpr().getBlock());
        return statement == null || RsStmtUtil.isTailStmt(statement)
            ? getName()
            : LocalizeValue.of(RsBundle.message("intention.name.remove.braces.from.single.expression.statement"));
    }

    @Nullable
    @Override
    public Context findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        RsBlockExpr blockExpr = PsiElementExt.ancestorStrict(element, RsBlockExpr.class);
        if (blockExpr == null) return null;
        if (RsBlockExprUtil.isUnsafe(blockExpr) || RsBlockExprUtil.isAsync(blockExpr)
            || RsBlockExprUtil.isTry(blockExpr) || RsBlockExprUtil.isConst(blockExpr)) return null;
        RsBlock block = blockExpr.getBlock();

        RsExprStmt singleStatement = (RsExprStmt) RsBlockUtil.singleStmt(block);
        if (singleStatement == null) return null;
        if (!PsiModificationUtil.canReplace(blockExpr)) return null;

        if (RsStmtUtil.isTailStmt(singleStatement) || RsTypesUtil.getType(singleStatement.getExpr()) instanceof TyUnit) {
            return new Context(blockExpr, singleStatement.getExpr());
        }
        return null;
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        PsiElement parent = ctx.getBlockExpr().getParent();
        if (parent instanceof RsMatchArm && ((RsMatchArm) parent).getComma() == null) {
            parent.add(new RsPsiFactory(project).createComma());
        }

        RsExpr element = ctx.getExpr();
        int caretOffset = editor.getCaretModel().getOffset();
        int relativeCaretPosition = Math.min(Math.max(caretOffset - element.getTextOffset(), 0), element.getTextLength());

        RsExpr insertedElement = (RsExpr) ctx.getBlockExpr().replace(element);
        EditorExt.moveCaretToOffset(editor, insertedElement, insertedElement.getTextOffset() + relativeCaretPosition);
    }
}
