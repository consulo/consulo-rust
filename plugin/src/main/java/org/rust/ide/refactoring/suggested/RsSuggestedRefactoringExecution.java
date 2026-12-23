/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.suggested;

import consulo.language.editor.refactoring.changeSignature.ParameterInfo;
import consulo.language.editor.refactoring.suggested.SuggestedChangeSignatureData;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringExecution;
import consulo.language.editor.refactoring.suggested.SuggestedRefactoringSupport;
import consulo.project.Project;
import consulo.ui.annotation.RequiredUIAccess;
import org.jspecify.annotations.Nullable;
import org.rust.ide.refactoring.changeSignature.Parameter;
import org.rust.ide.refactoring.changeSignature.ParameterProperty;
import org.rust.ide.refactoring.changeSignature.RsChangeFunctionSignatureConfig;
import org.rust.ide.refactoring.changeSignature.RsChangeSignatureProcessor;
import org.rust.lang.core.psi.RsExpr;
import org.rust.lang.core.psi.RsFunction;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class RsSuggestedRefactoringExecution extends SuggestedRefactoringExecution {
    public RsSuggestedRefactoringExecution(RsSuggestedRefactoringSupport support) {
        super(support);
    }

    @Override
    public @Nullable Object prepareChangeSignature(SuggestedChangeSignatureData data) {
        if (!(data.getDeclaration() instanceof RsFunction function)) {
            return null;
        }
        return RsChangeFunctionSignatureConfig.create(function);
    }

    @Override
    @RequiredUIAccess
    public CompletableFuture<?> performChangeSignature(
        SuggestedChangeSignatureData data,
        List<NewParameterValue> newParameterValues,
        @Nullable Object preparedData
    ) {
        // config holds the modified configuration changed by the user
        if (!(preparedData instanceof RsChangeFunctionSignatureConfig config)) {
            return CompletableFuture.completedFuture(null);
        }
        if (!(data.getDeclaration() instanceof RsFunction function)) {
            return CompletableFuture.completedFuture(null);
        }
        Project project = function.getProject();

        // At this point, function is restored to its old state
        // We need to create a new config which contains the original function,
        // but which has other attributes set to the modified configuration.
        RsChangeFunctionSignatureConfig originalConfig = RsChangeFunctionSignatureConfig.create(function);

        // We only care about attributes which change triggers the suggested refactoring dialog.
        // Currently it is name and parameters.
        originalConfig.setName(config.getName());

        SuggestedRefactoringSupport.Signature oldSignature = data.getOldSignature();
        SuggestedRefactoringSupport.Signature newSignature = data.getNewSignature();

        // We need to mark "new" parameters with the new parameter index and find parameters swaps.
        int newParameterIndex = 0;
        List<SuggestedRefactoringSupport.Parameter> signatureParameters = newSignature.getParameters();
        List<Parameter> configParameters = config.getParameters();
        int parameterCount = Math.min(signatureParameters.size(), configParameters.size());
        List<Parameter> parameters = new ArrayList<>(parameterCount);
        for (int i = 0; i < parameterCount; i++) {
            SuggestedRefactoringSupport.Parameter signatureParameter = signatureParameters.get(i);
            Parameter parameter = configParameters.get(i);
            SuggestedRefactoringSupport.Parameter oldParameter = oldSignature.parameterById(signatureParameter.getId());
            boolean isNewParameter = oldParameter == null;

            int index = oldParameter == null ? ParameterInfo.NEW_PARAMETER : oldSignature.parameterIndex(oldParameter);

            ParameterProperty<RsExpr> defaultValue = null;
            if (isNewParameter) {
                NewParameterValue newParameter =
                    newParameterIndex < newParameterValues.size() ? newParameterValues.get(newParameterIndex) : null;
                newParameterIndex++;
                if (newParameter instanceof NewParameterValue.Expression expression) {
                    defaultValue = ParameterProperty.fromItem(expression.expression() instanceof RsExpr expr ? expr : null);
                }
            }
            if (defaultValue == null) {
                defaultValue = new ParameterProperty.Empty<>();
            }

            parameters.add(new Parameter(parameter.getFactory(), parameter.getPatText(), parameter.getType(), index, defaultValue));
        }
        originalConfig.getParameters().clear();
        originalConfig.getParameters().addAll(parameters);

        return new RsChangeSignatureProcessor(project, originalConfig.createChangeInfo(false)).runAsync();
    }
}
