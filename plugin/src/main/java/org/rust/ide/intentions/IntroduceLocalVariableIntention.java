/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.editor.intention.preview.IntentionPreviewInfo;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import org.rust.ide.intentions.util.macros.InvokeInside;
import org.rust.ide.refactoring.introduceVariable.IntroduceVariableImpl;
import org.rust.ide.utils.PsiModificationUtil;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.RsBlock;
import org.rust.lang.core.psi.RsExpr;
import org.rust.lang.core.psi.RsExprStmt;
import org.rust.lang.core.psi.RsLambdaExpr;
import org.rust.lang.core.psi.RsMatchArm;
import org.rust.lang.core.psi.RsMatchExpr;
import org.rust.lang.core.psi.RsRetExpr;
import org.rust.lang.core.types.RsTypesUtil;
import org.rust.lang.core.types.ty.TyUnit;

import java.util.List;

public class IntroduceLocalVariableIntention extends RsElementBaseIntentionAction<RsExpr> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.IntroduceLocalVariableIntention";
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
        return RustLocalize.intentionIntroduceLocalVariableDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionIntroduceLocalVariableBefore(),
            RustLocalize.intentionIntroduceLocalVariableAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return RustLocalize.intentionNameIntroduceLocalVariable();
    }

    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    @Override
    public RsExpr findApplicableContext(Project project, Editor editor, PsiElement element) {
        PsiElement current = element;
        while (current != null && !(current instanceof RsBlock) && !(current instanceof RsMatchExpr) && !(current instanceof RsLambdaExpr)) {
            PsiElement parent = current.getParent();
            if (parent instanceof RsRetExpr
                || parent instanceof RsExprStmt
                || (parent instanceof RsMatchArm matchArm && current == matchArm.getExpr())
                || (parent instanceof RsLambdaExpr lambda && current == lambda.getExpr())) {
                if (current instanceof RsExpr expr) {
                    if (RsTypesUtil.getType(expr) instanceof TyUnit) return null;
                    if (!PsiModificationUtil.canReplace(expr)) return null;
                    return expr;
                }
            }
            current = current.getParent();
        }
        return null;
    }

    @Override
    public void invoke(Project project, Editor editor, RsExpr ctx) {
        IntroduceVariableImpl.extractExpression(editor, ctx, false, RustLocalize.commandNameIntroduceLocalVariable());
    }

    @Override
    protected IntentionPreviewInfo generatePreview(@Nonnull IntentionContext previewContext) {
        return IntentionPreviewInfo.EMPTY;
    }
}
