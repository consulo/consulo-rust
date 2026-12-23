/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.suggested;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.document.util.TextRange;
import consulo.language.Language;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringAvailability;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringExecution;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringStateChanges;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringSupport;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringUI;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.util.PsiTreeUtil;
import org.jspecify.annotations.Nullable;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.RsFunction;
import org.rust.lang.core.psi.RsPatBinding;
import org.rust.lang.core.psi.RsPatIdent;
import org.rust.lang.core.psi.RsValueParameterList;
import org.rust.lang.core.psi.ext.RsNameIdentifierOwner;

@ExtensionImpl
public class RsSuggestedRefactoringSupport implements SuggestedRefactoringSupport {
    @Override
    public SuggestedRefactoringAvailability getAvailability() {
        return new RsSuggestedRefactoringAvailability(this);
    }

    @Override
    public SuggestedRefactoringExecution getExecution() {
        return new RsSuggestedRefactoringExecution(this);
    }

    @Override
    public SuggestedRefactoringStateChanges getStateChanges() {
        return new RsSuggestedRefactoringStateChanges(this);
    }

    @Override
    public SuggestedRefactoringUI getUi() {
        return new RsSuggestedRefactoringUI();
    }

    @Override
    @RequiredReadAction
    public @Nullable TextRange importsRange(PsiFile psiFile) {
        return null;
    }

    @Override
    @RequiredReadAction
    public boolean isAnchor(PsiElement psiElement) {
        // May return true for const pat binding since we can't distinguish them
        // without name resolution, which is forbidden here.
        // Refactoring for constants is suppressed by `RsSuggestedRefactoringAvailability`.
        if (psiElement instanceof RsPatBinding) {
            return psiElement.getParent() instanceof RsPatIdent
                && PsiTreeUtil.getParentOfType(psiElement, RsValueParameterList.class) == null;
        }
        return psiElement instanceof RsNameIdentifierOwner;
    }

    @Override
    public boolean isIdentifierPart(char c) {
        return Character.isUnicodeIdentifierStart(c);
    }

    @Override
    public boolean isIdentifierStart(char c) {
        return Character.isUnicodeIdentifierPart(c);
    }

    @Override
    @RequiredReadAction
    public @Nullable TextRange nameRange(PsiElement anchor) {
        return nameIdentifierRange(anchor);
    }

    @Override
    @RequiredReadAction
    public @Nullable TextRange signatureRange(PsiElement anchor) {
        if (anchor instanceof RsFunction function) {
            PsiElement start = function.getIdentifier();
            RsValueParameterList valueParameterList = function.getValueParameterList();
            PsiElement lastChild = valueParameterList != null ? valueParameterList.getLastChild() : null;
            PsiElement end = lastChild != null ? lastChild : function.getIdentifier();
            return new TextRange(start.getTextRange().getStartOffset(), end.getTextRange().getEndOffset());
        }
        return nameIdentifierRange(anchor);
    }

    @Override
    public Language getLanguage() {
        return RsLanguage.INSTANCE;
    }

    @RequiredReadAction
    private static @Nullable TextRange nameIdentifierRange(PsiElement anchor) {
        if (anchor instanceof RsNameIdentifierOwner owner) {
            PsiElement nameIdentifier = owner.getNameIdentifier();
            return nameIdentifier != null ? nameIdentifier.getTextRange() : null;
        }
        return null;
    }
}
