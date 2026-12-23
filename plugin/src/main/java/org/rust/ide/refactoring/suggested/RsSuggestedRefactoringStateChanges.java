/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.suggested;

import consulo.annotation.access.RequiredReadAction;
import consulo.document.util.TextRange;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringState;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringStateChanges;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringSupport;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiNamedElement;
import org.jspecify.annotations.Nullable;
import org.rust.lang.core.psi.RsElementTypes;
import org.rust.lang.core.psi.RsFunction;
import org.rust.lang.core.psi.RsPat;
import org.rust.lang.core.psi.RsPatIdent;
import org.rust.lang.core.psi.RsRetType;
import org.rust.lang.core.psi.RsTypeReference;
import org.rust.lang.core.psi.RsValueParameter;
import org.rust.lang.core.psi.ext.impl.RsElementUtil;
import org.rust.lang.core.psi.ext.impl.RsFunctionUtil;

import java.util.ArrayList;
import java.util.List;

public class RsSuggestedRefactoringStateChanges extends SuggestedRefactoringStateChanges {
    public RsSuggestedRefactoringStateChanges(RsSuggestedRefactoringSupport support) {
        super(support);
    }

    @Override
    @RequiredReadAction
    public List<@Nullable TextRange> parameterMarkerRanges(PsiElement anchor) {
        if (!(anchor instanceof RsFunction function)) {
            return List.of();
        }
        List<@Nullable TextRange> result = new ArrayList<>();
        for (RsValueParameter parameter : RsFunctionUtil.getRawValueParameters(function)) {
            PsiElement colon = null;
            for (PsiElement child : RsElementUtil.getChildrenWithLeaves(parameter)) {
                if (RsElementUtil.getElementType(child) == RsElementTypes.COLON) {
                    colon = child;
                    break;
                }
            }
            // one entry per parameter: the marker ranges are matched with the parameters by index
            result.add(colon != null ? colon.getTextRange() : null);
        }
        return result;
    }

    @Override
    @RequiredReadAction
    public SuggestedRefactoringSupport.@Nullable Signature signature(PsiElement anchor, @Nullable SuggestedRefactoringState prevState) {
        if (anchor instanceof RsFunction function) {
            String name = function.getName();
            if (name == null) {
                return null;
            }
            RsRetType retType = function.getRetType();
            String returnType = retType != null ? retType.getText() : null;

            List<RsValueParameter> functionParameters = RsFunctionUtil.getRawValueParameters(function);
            // Ignore signatures with invalid parameters
            for (RsValueParameter param : functionParameters) {
                if (param.getPat() == null || param.getTypeReference() == null) {
                    return null;
                }
            }

            List<SuggestedRefactoringSupport.Parameter> parameters = new ArrayList<>(functionParameters.size());
            for (RsValueParameter param : functionParameters) {
                RsPat pat = param.getPat();
                RsTypeReference typeReference = param.getTypeReference();
                parameters.add(new SuggestedRefactoringSupport.Parameter(
                    new Object(),
                    pat != null ? pat.getText() : "",
                    typeReference != null ? typeReference.getText() : "",
                    new RsParameterAdditionalData(pat instanceof RsPatIdent)
                ));
            }
            SuggestedRefactoringSupport.Signature signature = SuggestedRefactoringSupport.Signature.create(
                name, returnType, parameters, new RsSignatureAdditionalData(true)
            );
            if (signature == null) {
                return null;
            }
            if (prevState == null) {
                return signature;
            }
            else {
                return matchParametersWithPrevState(signature, anchor, prevState);
            }
        }
        else {
            String name = anchor instanceof PsiNamedElement namedElement ? namedElement.getName() : null;
            if (name == null) {
                return null;
            }
            return SuggestedRefactoringSupport.Signature.create(name, null, List.of(), new RsSignatureAdditionalData(false));
        }
    }
}
