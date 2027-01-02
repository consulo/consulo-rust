/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.ast.IElementType;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import org.rust.RsBundle;
import org.rust.ide.intentions.util.macros.InvokeInside;
import org.rust.ide.utils.PsiModificationUtil;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.RsBinaryExpr;
import org.rust.lang.core.psi.RsElementTypes;
import org.rust.lang.core.psi.ext.impl.RsBinaryExprUtil;
import org.rust.lang.core.psi.ext.impl.RsPsiJavaUtil;
import org.rust.lang.core.psi.impl.RsPsiFactory;

import java.util.List;

public class FlipBinaryExpressionIntention extends RsElementBaseIntentionAction<RsBinaryExpr> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.FlipBinaryExpressionIntention";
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
        return RustLocalize.intentionFlipBinaryExpressionDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionFlipBinaryExpressionBefore(),
            RustLocalize.intentionFlipBinaryExpressionAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.flip.binary.expression"));
    }

    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    private static final List<IElementType> COMMUNICATIVE_OPERATORS = List.of(
        RsElementTypes.PLUS, RsElementTypes.MUL, RsElementTypes.AND,
        RsElementTypes.OR, RsElementTypes.XOR, RsElementTypes.EQEQ, RsElementTypes.EXCLEQ
    );

    private static final List<IElementType> CHANGE_SEMANTICS_OPERATORS = List.of(
        RsElementTypes.MINUS, RsElementTypes.DIV, RsElementTypes.REM,
        RsElementTypes.ANDAND, RsElementTypes.OROR, RsElementTypes.GTGT, RsElementTypes.LTLT
    );

    private static final List<IElementType> COMPARISON_OPERATORS = List.of(
        RsElementTypes.GT, RsElementTypes.GTEQ, RsElementTypes.LT, RsElementTypes.LTEQ
    );

    @Override
    public LocalizeValue getText(RsBinaryExpr ctx) {
        PsiElement op = RsBinaryExprUtil.getOperator(ctx);
        String opText = op.getText();
        IElementType opType = RsPsiJavaUtil.elementType(op);
        if (COMMUNICATIVE_OPERATORS.contains(opType)) {
            return LocalizeValue.of(RsBundle.message("intention.name.flip", opText));
        }
        if (CHANGE_SEMANTICS_OPERATORS.contains(opType)) {
            return LocalizeValue.of(RsBundle.message("intention.name.flip.changes.semantics", opText));
        }
        return LocalizeValue.of(RsBundle.message("intention.name.flip.to", opText, flippedOp(opText)));
    }

    @Override
    public RsBinaryExpr findApplicableContext(Project project, Editor editor, PsiElement element) {
        RsBinaryExpr binaryExpr = RsPsiJavaUtil.ancestorStrict(element, RsBinaryExpr.class);
        if (binaryExpr == null) return null;
        if (element.getParent() != binaryExpr.getBinaryOp()) return null;
        if (binaryExpr.getRight() == null) return null;
        if (!PsiModificationUtil.canReplace(binaryExpr)) return null;
        IElementType opType = RsPsiJavaUtil.elementType(RsBinaryExprUtil.getOperator(binaryExpr));
        if (!COMMUNICATIVE_OPERATORS.contains(opType)
            && !CHANGE_SEMANTICS_OPERATORS.contains(opType)
            && !COMPARISON_OPERATORS.contains(opType)) return null;
        return binaryExpr;
    }

    @Override
    public void invoke(Project project, Editor editor, RsBinaryExpr ctx) {
        if (ctx.getRight() == null) return;
        String right = ctx.getRight().getText();
        String left = ctx.getLeft().getText();
        String op = flippedOp(RsBinaryExprUtil.getOperator(ctx).getText());
        ctx.replace(new RsPsiFactory(project).createExpression(right + " " + op + " " + left));
    }

    public static String flippedOp(String op) {
        switch (op) {
            case ">": return "<";
            case ">=": return "<=";
            case "<": return ">";
            case "<=": return ">=";
            default: return op;
        }
    }
}
