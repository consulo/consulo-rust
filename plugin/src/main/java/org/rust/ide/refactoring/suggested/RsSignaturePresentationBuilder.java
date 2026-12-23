/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.suggested;

import consulo.language.editor.refactoring.suggested.SignatureChangePresentationModel.TextFragment.Leaf;
import consulo.language.editor.refactoring.suggested.SignaturePresentationBuilder;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringSupport;

public class RsSignaturePresentationBuilder extends SignaturePresentationBuilder {
    public RsSignaturePresentationBuilder(
        SuggestedRefactoringSupport.Signature signature,
        SuggestedRefactoringSupport.Signature otherSignature,
        boolean isOldSignature
    ) {
        super(signature, otherSignature, isOldSignature);
    }

    @Override
    public void buildPresentation() {
        if (!(signature.getAdditionalData() instanceof RsSignatureAdditionalData additionalData)) {
            return;
        }

        String name = signature.getName();
        fragments.add(new Leaf(name, effect(signature.getName(), otherSignature.getName())));

        if (additionalData.isFunction()) {
            buildParameterList((fragments, parameter, correspondingParameter) -> {
                fragments.add(leaf(
                    parameter.getName(),
                    correspondingParameter != null ? correspondingParameter.getName() : parameter.getName()
                ));
                fragments.add(new Leaf(": "));
                fragments.add(leaf(
                    parameter.getType(),
                    correspondingParameter != null ? correspondingParameter.getType() : parameter.getType()
                ));
            });
        }
    }
}
