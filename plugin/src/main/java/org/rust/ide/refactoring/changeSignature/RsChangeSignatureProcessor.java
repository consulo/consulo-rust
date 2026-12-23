/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.changeSignature;

import consulo.project.Project;
import consulo.language.editor.refactoring.changeSignature.ChangeInfo;
import consulo.language.editor.refactoring.changeSignature.ChangeSignatureProcessorBase;
import consulo.usage.BaseUsageViewDescriptor;
import consulo.usage.UsageInfo;
import consulo.usage.UsageViewDescriptor;
import jakarta.annotation.Nonnull;

public class RsChangeSignatureProcessor extends ChangeSignatureProcessorBase {

    public RsChangeSignatureProcessor(@Nonnull Project project, @Nonnull ChangeInfo changeInfo) {
        super(project, changeInfo);
    }

    @Nonnull
    @Override
    protected UsageViewDescriptor createUsageViewDescriptor(@Nonnull UsageInfo[] usages) {
        return new BaseUsageViewDescriptor(getChangeInfo().getMethod());
    }

    public static void runChangeSignatureRefactoring(@Nonnull RsChangeFunctionSignatureConfig config) {
        new RsChangeSignatureProcessor(config.getFunction().getProject(), config.createChangeInfo()).run();
    }
}
