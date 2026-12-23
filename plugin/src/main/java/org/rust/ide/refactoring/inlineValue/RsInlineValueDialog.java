/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.inlineValue;

import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.language.editor.refactoring.RefactoringBundle;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.RsBundle;
import org.rust.ide.refactoring.RsInlineDialog;

public class RsInlineValueDialog extends RsInlineDialog {
    @Nonnull
    private final InlineValueContext myContext;
    private final int myOccurrencesNumber;

    public RsInlineValueDialog(@Nonnull InlineValueContext context) {
        this(context, context.getElement().getProject());
    }

    public RsInlineValueDialog(@Nonnull InlineValueContext context, @Nonnull Project project) {
        super(context.getElement(), context.getReference(), project);
        myContext = context;
        myOccurrencesNumber = initOccurrencesNumber(context.getElement());
    }

    @Override
    protected void doAction() {
        InlineValueMode mode;
        if (isInlineThisOnly()) {
            mode = InlineValueMode.INLINE_THIS_ONLY;
        }
        else if (isKeepTheDeclaration()) {
            mode = InlineValueMode.INLINE_ALL_AND_KEEP_ORIGINAL;
        }
        else {
            mode = InlineValueMode.INLINE_ALL_AND_REMOVE_ORIGINAL;
        }
        RsInlineValueProcessor processor = new RsInlineValueProcessor(myProject, myContext, mode);
        invokeRefactoring(processor);
    }

    @Nonnull
    @Override
    protected LocalizeValue getBorderTitle() {
        return LocalizeValue.of(RefactoringBundle.message("inline.field.border.title"));
    }

    @Nonnull
    @Override
    protected LocalizeValue getNameLabelText() {
        String type = myContext.getType();
        String capitalizedType = type.substring(0, 1).toUpperCase() + type.substring(1);
        return LocalizeValue.of(RsBundle.message("label.", capitalizedType, myContext.getName(), getOccurrencesText(myOccurrencesNumber)));
    }

    @Nonnull
    @Override
    protected LocalizeValue getInlineAllText() {
        String text = myContext.getElement().isWritable()
            ? "all.references.and.remove.the.local"
            : "all.invocations.in.project";
        return LocalizeValue.of(RefactoringBundle.message(text));
    }

    @Nonnull
    @Override
    protected LocalizeValue getInlineThisText() {
        return LocalizeValue.of(RsBundle.message("radio.inline.this.only.keep", myContext.getType()));
    }

    @Nonnull
    @Override
    protected LocalizeValue getKeepTheDeclarationText() {
        if (myContext.getElement().isWritable()) {
            return LocalizeValue.of(RsBundle.message("radio.inline.all.references.keep", myContext.getType()));
        }
        return super.getKeepTheDeclarationText();
    }

    @Override
    public @Nullable String getHelpId() {
        return "refactoring.inlineVariable";
    }
}
