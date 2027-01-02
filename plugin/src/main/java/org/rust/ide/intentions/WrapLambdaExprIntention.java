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
import org.rust.lang.core.psi.RsBlockExpr;
import org.rust.lang.core.psi.RsExpr;
import org.rust.lang.core.psi.RsLambdaExpr;
import org.rust.lang.core.psi.ext.impl.PsiElementExt;
import org.rust.lang.core.psi.ext.impl.RsBlockUtil;
import org.rust.lang.core.psi.ext.impl.RsFunctionUtil;
import org.rust.lang.core.psi.impl.RsPsiFactory;
import org.rust.openapiext.ui.EditorExt;

import java.util.List;

public class WrapLambdaExprIntention extends RsElementBaseIntentionAction<RsExpr> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.WrapLambdaExprIntention";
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
        return RustLocalize.intentionWrapLambdaExprDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionWrapLambdaExprBefore(),
            RustLocalize.intentionWrapLambdaExprAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.add.braces.to.lambda.expression"));
    }

    @Nonnull
    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    @Nullable
    @Override
    public RsExpr findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        RsLambdaExpr lambdaExpr = PsiElementExt.ancestorStrict(element, RsLambdaExpr.class);
        if (lambdaExpr == null) return null;
        RsExpr body = lambdaExpr.getExpr();
        if (body == null) return null;
        if (body instanceof RsBlockExpr) return null;
        if (!PsiModificationUtil.canReplace(body)) return null;
        return body;
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull RsExpr ctx) {
        int relativeCaretPosition = editor.getCaretModel().getOffset() - ctx.getTextOffset();

        String bodyStr = "\n" + ctx.getText() + "\n";
        RsBlockExpr blockExpr = new RsPsiFactory(project).createBlockExpr(bodyStr);

        RsBlockExpr insertedBlock = (RsBlockExpr) ctx.replace(blockExpr);
        PsiElement tailStmt = RsBlockUtil.getSyntaxTailStmt(insertedBlock.getBlock());
        if (tailStmt == null) return;
        int offset = tailStmt.getTextOffset();
        EditorExt.moveCaretToOffset(editor, insertedBlock, offset + relativeCaretPosition);
    }
}
