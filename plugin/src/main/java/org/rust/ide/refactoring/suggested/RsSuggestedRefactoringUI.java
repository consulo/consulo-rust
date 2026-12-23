/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.suggested;

import consulo.language.editor.refactoring.suggested.SignaturePresentationBuilder;
import consulo.language.editor.refactoring.suggested.SuggestedChangeSignatureData;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringExecution;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringSupport;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringUI;
import consulo.language.psi.PsiCodeFragment;
import org.jspecify.annotations.Nullable;
import org.rust.lang.core.imports.ImportUtils;
import org.rust.lang.core.psi.RsExpr;
import org.rust.lang.core.psi.ext.RsElement;
import org.rust.lang.core.psi.ext.RsMod;
import org.rust.lang.core.psi.impl.RsExpressionCodeFragment;

import java.util.ArrayList;
import java.util.List;

public class RsSuggestedRefactoringUI extends SuggestedRefactoringUI {
    @Override
    public SignaturePresentationBuilder createSignaturePresentationBuilder(
        SuggestedRefactoringSupport.Signature signature,
        SuggestedRefactoringSupport.Signature otherSignature,
        boolean isOldSignature
    ) {
        return new RsSignaturePresentationBuilder(signature, otherSignature, isOldSignature);
    }

    @Override
    public List<NewParameterData> extractNewParameterData(SuggestedChangeSignatureData data) {
        if (!(data.getDeclaration() instanceof RsElement declaration)) {
            return List.of();
        }
        RsMod importContext = ImportUtils.createVirtualImportContext(declaration);

        List<NewParameterData> result = new ArrayList<>();
        for (SuggestedRefactoringSupport.Parameter parameter : data.getNewSignature().getParameters()) {
            if (data.getOldSignature().parameterById(parameter.getId()) != null) {
                continue;
            }
            String name = parameter.getName();
            result.add(new NewParameterData(
                name,
                new RsExpressionCodeFragment(importContext.getProject(), "", importContext, importContext),
                false
            ));
        }
        return result;
    }

    @Override
    public SuggestedRefactoringExecution.NewParameterValue.@Nullable Expression extractValue(PsiCodeFragment fragment) {
        RsExpr expr = ((RsExpressionCodeFragment) fragment).getExpr();
        return expr != null ? new SuggestedRefactoringExecution.NewParameterValue.Expression(expr) : null;
    }
}
