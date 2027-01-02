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
import org.rust.ide.utils.ExprUtil;
import org.rust.ide.utils.PsiModificationUtil;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.impl.LogicOp;
import org.rust.lang.core.psi.ext.impl.PsiElementExt;
import org.rust.lang.core.psi.ext.impl.RsBinaryExprUtil;
import org.rust.lang.core.psi.ext.impl.RsBinaryOpUtil;
import org.rust.lang.core.psi.ext.impl.RsFunctionUtil;
import org.rust.lang.core.psi.impl.*;

import java.util.List;

public class SplitIfIntention extends RsElementBaseIntentionAction<SplitIfIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.SplitIfIntention";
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
        return RustLocalize.intentionSplitIfDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionSplitIfBefore(),
            RustLocalize.intentionSplitIfAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getText(@Nonnull Context ctx) {
        return LocalizeValue.of(RsBundle.message("intention.name.split.into.if.s"));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.family.name.split.if"));
    }

    @Nonnull
    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    public static class Context {
        private final RsBinaryOp myBinaryOp;
        private final LogicOp myOperatorType;
        private final RsExpr myConditionExpr;
        private final RsIfExpr myIfExpr;

        public Context(@Nonnull RsBinaryOp binaryOp, @Nonnull LogicOp operatorType,
                       @Nonnull RsExpr conditionExpr, @Nonnull RsIfExpr ifExpr) {
            myBinaryOp = binaryOp;
            myOperatorType = operatorType;
            myConditionExpr = conditionExpr;
            myIfExpr = ifExpr;
        }

        @Nonnull
        public RsBinaryOp getBinaryOp() {
            return myBinaryOp;
        }

        @Nonnull
        public LogicOp getOperatorType() {
            return myOperatorType;
        }

        @Nonnull
        public RsExpr getConditionExpr() {
            return myConditionExpr;
        }

        @Nonnull
        public RsIfExpr getIfExpr() {
            return myIfExpr;
        }
    }

    @Nullable
    @Override
    public Context findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        RsBinaryExpr binExpr = PsiElementExt.ancestorStrict(element, RsBinaryExpr.class);
        if (binExpr == null) return null;
        if (!(RsBinaryOpUtil.getOperatorType(binExpr) instanceof LogicOp)) return null;
        RsBinaryOp binaryOp = binExpr.getBinaryOp();
        if (!(RsBinaryOpUtil.getOperatorType(binaryOp) instanceof LogicOp)) return null;
        LogicOp operatorType = (LogicOp) RsBinaryOpUtil.getOperatorType(binaryOp);
        if (element.getParent() != binaryOp) return null;
        RsCondition condition = findCondition(binExpr);
        if (condition == null) return null;
        RsExpr condExpr = condition.getExpr();
        if (condExpr != null && PsiElementExt.descendantOfTypeOrSelf(condExpr, RsLetExpr.class) != null) return null;
        RsExpr conditionExpr = ExprUtil.skipParenExprDown(condition);
        if (conditionExpr == null) return null;
        RsIfExpr ifStatement = PsiElementExt.ancestorOrSelf(condition, RsIfExpr.class);
        if (ifStatement == null) return null;
        if (!PsiModificationUtil.canReplace(ifStatement)) return null;
        return new Context(binaryOp, operatorType, conditionExpr, ifStatement);
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        RsBinaryOp binaryOp = ctx.getBinaryOp();
        LogicOp operatorType = ctx.getOperatorType();
        RsExpr conditionExpr = ctx.getConditionExpr();
        RsIfExpr ifStatement = ctx.getIfExpr();
        RsBlock block = ifStatement.getBlock();
        String thenBranch = block != null ? block.getText() : "{ }";
        RsElseBranch elseBranch = ifStatement.getElseBranch();
        String elseBranchText = elseBranch != null ? elseBranch.getText() : "";

        String leftCondition = leftPart(conditionExpr, binaryOp);
        String rightCondition = rightPart(conditionExpr, binaryOp);

        String generatedCode;
        if (operatorType == LogicOp.AND) {
            generatedCode = "if " + leftCondition + " { if " + rightCondition + " " + thenBranch + " " + elseBranchText + " } " + elseBranchText;
        } else {
            generatedCode = "if " + leftCondition + " " + thenBranch + " else if " + rightCondition + " " + thenBranch + " " + elseBranchText;
        }

        RsIfExpr newIfStatement = (RsIfExpr) new RsPsiFactory(project).createExpression(generatedCode);
        ifStatement.replace(newIfStatement);
    }

    @Nonnull
    private static String leftPart(@Nonnull RsExpr condition, @Nonnull RsBinaryOp op) {
        return condition.getText().substring(0, op.getTextOffset() - condition.getTextOffset());
    }

    @Nonnull
    private static String rightPart(@Nonnull RsExpr condition, @Nonnull RsBinaryOp op) {
        return condition.getText().substring(op.getTextOffset() + op.getTextLength() - condition.getTextOffset());
    }

    @Nullable
    private static RsCondition findCondition(@Nonnull RsBinaryExpr binExpr) {
        PsiElement parent = ExprUtil.skipParenExprUp(binExpr).getParent();
        while (parent instanceof RsBinaryExpr && RsBinaryExprUtil.getOperatorType((RsBinaryExpr) parent) == RsBinaryExprUtil.getOperatorType(binExpr)) {
            parent = parent.getParent();
        }
        if (parent instanceof RsCondition) {
            return (RsCondition) parent;
        }
        return null;
    }
}
