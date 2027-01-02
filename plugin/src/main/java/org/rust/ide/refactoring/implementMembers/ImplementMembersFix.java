/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.implementMembers;

import consulo.codeEditor.Editor;
import consulo.language.editor.inspection.EditorQuickFixOnPsiElement;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.RsBundle;
import org.rust.ide.refactoring.implementMembers.ImplementMembersImpl;
import org.rust.lang.core.psi.RsImplItem;

/**
 * Adds unimplemented methods and associated types to an impl block
 */
public class ImplementMembersFix extends EditorQuickFixOnPsiElement {

    public ImplementMembersFix(@Nonnull RsImplItem implBody) {
        super(implBody);
    }

    @Nonnull
    @Override
    public consulo.localize.LocalizeValue getText() {
        return consulo.localize.LocalizeValue.of(RsBundle.message("intention.name.implement.members"));
        }

    @Nonnull
    public consulo.localize.LocalizeValue getFamilyName() {
        return getText();
        }

    @Override
    public boolean startInWriteAction() {
        return false;
    }

    @Nonnull
    @Override
    public PsiElement getElementToMakeWritable(@Nonnull PsiFile currentFile) {
        return currentFile;
    }

    @Override
    public void invoke(
        Project project,
        PsiFile file,
        @Nullable Editor editor,
        PsiElement startElement,
        PsiElement endElement
    ) {
        RsImplItem impl = (RsImplItem) startElement;
        ImplementMembersImpl.generateTraitMembers(impl, editor);
    }
}
