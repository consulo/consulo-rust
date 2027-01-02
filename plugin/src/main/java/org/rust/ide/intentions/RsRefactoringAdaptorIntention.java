/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.dataContext.DataContext;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.SingleFixIntentionTool;
import consulo.localize.LocalizeValue;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.ide.refactoring.RsBaseEditorRefactoringAction;

public abstract class RsRefactoringAdaptorIntention extends SingleFixIntentionTool {

    @Nonnull
    public abstract RsBaseEditorRefactoringAction getRefactoringAction();

    // refactorings start its own write action
    @Override
    public boolean startInWriteAction() {
        return false;
    }

    @Override
    @Nullable
    protected LocalizeValue getFixName(@Nonnull IntentionContext context) {
        if (!IntentionContext.canModify(context.file())) return null;
        return CaretElements.find(context, element -> getRefactoringAction()
            .isAvailableOnElementInEditorAndFile(element, context.editor(), context.file(), DataContext.EMPTY_CONTEXT) ? getName() : null);
    }

    @Override
    protected void applyFix(@Nonnull IntentionContext context) {
        getRefactoringAction()
            .getHandler(DataContext.EMPTY_CONTEXT)
            .invoke(context.project(), context.editor(), context.file(), DataContext.EMPTY_CONTEXT);
    }
}
