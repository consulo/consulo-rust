/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */
package org.rust.ide.refactoring.introduceVariable;

import consulo.codeEditor.Editor;
import consulo.dataContext.DataContext;
import consulo.language.editor.refactoring.action.RefactoringActionHandler;
import consulo.language.editor.refactoring.localize.RefactoringLocalize;
import consulo.language.editor.refactoring.util.CommonRefactoringUtil;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import consulo.ui.annotation.RequiredUIAccess;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.lang.core.psi.RsExpr;
import org.rust.lang.core.psi.impl.RsFile;

import java.util.List;
import java.util.function.Consumer;

import static org.rust.ide.refactoring.ExtraxtExpressionUiUtils.showExpressionChooser;
import static org.rust.ide.refactoring.ExtraxtExpressionUtils.findCandidateExpressionsToExtract;

public class RsIntroduceVariableHandler implements RefactoringActionHandler {
    @Override
    @RequiredUIAccess
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiFile file, @Nullable DataContext dataContext) {
        if (!(file instanceof RsFile)) return;
        List<RsExpr> exprs = findCandidateExpressionsToExtract(editor, (RsFile) file);

        if (exprs.isEmpty()) {
            LocalizeValue message = editor.getSelectionModel().hasSelection()
                ? RefactoringLocalize.selectedBlockShouldRepresentAnExpression()
                : RefactoringLocalize.refactoringIntroduceSelectionError();
            LocalizeValue title = RefactoringLocalize.introduceVariableTitle();
            String helpId = "refactoring.extractVariable";
            CommonRefactoringUtil.showErrorHint(project, editor, message, title, helpId);
        } else {
            Consumer<RsExpr> extractor = expr ->
                IntroduceVariableImpl.extractExpression(editor, expr, false, RustLocalize.commandNameIntroduceLocalVariable());
            if (exprs.size() == 1) {
                extractor.accept(exprs.get(0));
            } else {
                showExpressionChooser(editor, exprs, extractor::accept);
            }
        }
    }

    @Override
    @RequiredUIAccess
    public void invoke(@Nonnull Project project, @Nonnull PsiElement [] elements, @Nullable DataContext dataContext) {
        // this doesn't get called from the editor.
    }
}
