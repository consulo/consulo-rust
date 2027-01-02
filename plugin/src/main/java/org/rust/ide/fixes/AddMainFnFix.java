/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.fixes;

import consulo.codeEditor.Editor;
import consulo.language.editor.inspection.EditorQuickFixOnPsiElement;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.RsBundle;
import org.rust.lang.core.psi.RsFunction;
import org.rust.lang.core.psi.ext.impl.RsFunctionUtil;
import org.rust.lang.core.psi.impl.RsPsiFactory;

public class AddMainFnFix extends EditorQuickFixOnPsiElement {

    public AddMainFnFix(@Nonnull PsiElement file) {
        super(file);
    }

    @Nonnull
        public consulo.localize.LocalizeValue getFamilyName() {
        return consulo.localize.LocalizeValue.of(RsBundle.message("intention.family.name.add.fn.main"));
    }

    @Nonnull
    @Override
    public consulo.localize.LocalizeValue getText() {
        return getFamilyName();
    }

    @Override
    public void invoke(Project project, PsiFile file, @Nullable Editor editor,
                       PsiElement startElement, PsiElement endElement) {
        RsFunction function = (RsFunction) file.add(new RsPsiFactory(project).createFunction("fn main() { }"));
        var block = RsFunctionUtil.getBlock(function);
        if (block == null) return;
        var lbrace = block.getLbrace();
        if (lbrace == null) return;
        if (editor != null) {
            editor.getCaretModel().moveToOffset(lbrace.getTextOffset() + 1);
        }
    }
}
