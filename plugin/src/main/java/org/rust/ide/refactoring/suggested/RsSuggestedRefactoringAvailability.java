/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.suggested;

import consulo.annotation.access.RequiredReadAction;
import consulo.language.editor.refactoring.suggested.SuggestedChangeSignatureData;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringAvailability;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringData;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringState;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringSupport;
import consulo.language.editor.refactoring.suggested.SuggestedRenameData;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiNamedElement;
import consulo.localize.LocalizeValue;
import org.jspecify.annotations.Nullable;
import org.rust.ide.refactoring.changeSignature.RsChangeSignatureHandler;
import org.rust.lang.core.psi.RsFunction;
import org.rust.lang.core.psi.RsMembers;
import org.rust.lang.core.psi.RsPatBinding;
import org.rust.lang.core.psi.RsTraitItem;
import org.rust.lang.core.psi.ext.impl.RsPatBindingUtil;

public class RsSuggestedRefactoringAvailability extends SuggestedRefactoringAvailability {
    public RsSuggestedRefactoringAvailability(RsSuggestedRefactoringSupport support) {
        super(support);
    }

    @Override
    @RequiredReadAction
    public @Nullable SuggestedRefactoringData detectAvailableRefactoring(SuggestedRefactoringState state) {
        PsiElement declaration = state.getDeclaration();
        if (declaration instanceof RsFunction function && hasComplexChanges(function, state.getOldSignature(), state.getNewSignature())) {
            return SuggestedChangeSignatureData.create(state, LocalizeValue.ofNullable(function.getName()));
        }
        if (!(declaration instanceof PsiNamedElement namedElement)) {
            return null;
        }
        return new SuggestedRenameData(namedElement, state.getOldSignature().getName());
    }

    @Override
    @RequiredReadAction
    public boolean shouldSuppressRefactoringForDeclaration(SuggestedRefactoringState state) {
        PsiElement declaration = state.getDeclaration();
        if (declaration instanceof RsFunction) {
            if (!(state.restoredDeclarationCopy() instanceof RsFunction function)) {
                return false;
            }
            return !RsChangeSignatureHandler.isChangeSignatureAvailable(function);
        }
        else if (declaration instanceof RsPatBinding) {
            if (!(state.restoredDeclarationCopy() instanceof RsPatBinding binding)) {
                return false;
            }
            return RsPatBindingUtil.isReferenceToConstant(binding);
        }
        else {
            return false;
        }
    }

    private boolean hasComplexChanges(
        RsFunction function,
        SuggestedRefactoringSupport.Signature oldSignature,
        SuggestedRefactoringSupport.Signature newSignature
    ) {
        // Condition order is important here.
        // hasTypeChanges cannot be called if parameters were removed or added
        if (hasParameterAddedRemovedOrReordered(oldSignature, newSignature)) {
            return true;
        }

        // Type changes can only be observed by child method signatures
        // function.owner is not used here on purpose, to avoid using resolve
        PsiElement parent = function.getParent();
        if (parent instanceof RsMembers && parent.getParent() instanceof RsTraitItem && hasTypeChanges(oldSignature, newSignature)) {
            return true;
        }

        return hasNameChanges(oldSignature, newSignature);
    }

    /**
     * Find if any parameter with a simple identifier was renamed.
     */
    private static boolean hasNameChanges(
        SuggestedRefactoringSupport.Signature oldSignature,
        SuggestedRefactoringSupport.Signature newSignature
    ) {
        for (SuggestedRefactoringSupport.Parameter parameter : newSignature.getParameters()) {
            SuggestedRefactoringSupport.Parameter oldParam = oldSignature.parameterById(parameter.getId());
            if (oldParam == null) {
                continue;
            }
            if (!(oldParam.getAdditionalData() instanceof RsParameterAdditionalData oldData)) {
                continue;
            }
            if (!(parameter.getAdditionalData() instanceof RsParameterAdditionalData newData)) {
                continue;
            }

            if (oldData.isPatIdent() && newData.isPatIdent() && !oldParam.getName().equals(parameter.getName())) {
                return true;
            }
        }

        return false;
    }
}
