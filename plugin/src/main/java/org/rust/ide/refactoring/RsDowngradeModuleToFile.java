/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */
package org.rust.ide.refactoring;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.access.RequiredWriteAction;
import consulo.annotation.component.ActionImpl;
import consulo.annotation.component.ActionParentRef;
import consulo.annotation.component.ActionRef;
import consulo.codeEditor.Editor;
import consulo.dataContext.DataContext;
import consulo.language.Language;
import consulo.language.editor.refactoring.action.BaseRefactoringAction;
import consulo.language.editor.refactoring.action.RefactoringActionHandler;
import consulo.language.editor.refactoring.move.fileOrDirectory.MoveFilesOrDirectoriesUtil;
import consulo.language.psi.PsiDirectory;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiFileSystemItem;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import consulo.ui.annotation.RequiredUIAccess;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.lang.RsConstants;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.impl.RsFile;
import org.rust.openapiext.OpenApiUtil;

@ActionImpl(
    id = "Rust.RsDowngradeModuleToFile",
    parents = @ActionParentRef(
        value = @ActionRef(id = "RefactoringMenu")
    )
)
public class RsDowngradeModuleToFile extends BaseRefactoringAction {
    public RsDowngradeModuleToFile() {
        getTemplatePresentation().setText(RustLocalize.actionRustRsdowngrademoduletofileText());
        getTemplatePresentation().setDescription(RustLocalize.actionRustRsdowngrademoduletofileDescription());
    }

    @Override
    @RequiredReadAction
    protected boolean isEnabledOnElements(@Nonnull PsiElement[] elements) {
        for (PsiElement element : elements) {
            if (!isDirectoryMod(element)) return false;
        }
        return true;
    }

    @Override
    @RequiredReadAction
    protected boolean isAvailableOnElementInEditorAndFile(
        @Nonnull PsiElement element,
        @Nonnull Editor editor,
        @Nonnull PsiFile file,
        @Nonnull DataContext context
    ) {
        return isDirectoryMod(file);
    }

    @Nonnull
    @Override
    protected RefactoringActionHandler getHandler(@Nonnull DataContext dataContext) {
        return HANDLER;
    }

    @Override
    protected boolean isAvailableInEditorOnly() {
        return false;
    }

    @Override
    protected boolean isAvailableForLanguage(@Nonnull Language language) {
        return language.is(RsLanguage.INSTANCE) || language.is(Language.ANY);
    }

    private static final RefactoringActionHandler HANDLER = new RefactoringActionHandler() {
        @Override
        @RequiredUIAccess
        public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiFile file, @Nullable DataContext dataContext) {
            invoke(project, new PsiElement[]{file}, dataContext);
        }

        @Override
        @RequiredUIAccess
        public void invoke(@Nonnull Project project, @Nonnull PsiElement[] elements, @Nullable DataContext dataContext) {
            OpenApiUtil.runWriteCommandAction(project, RustLocalize.actionRustRsdowngrademoduletofileText(), () -> {
                for (PsiElement element : elements) {
                    contractModule((PsiFileSystemItem) element);
                }
            });
        }
    };

    @RequiredWriteAction
    private static void contractModule(@Nonnull PsiFileSystemItem fileOrDirectory) {
        OpenApiUtil.checkWriteAccessAllowed();

        RsFile file;
        PsiDirectory dir;
        if (fileOrDirectory instanceof RsFile rsFile) {
            file = rsFile;
            dir = file.getParent();
        } else if (fileOrDirectory instanceof PsiDirectory psiDirectory) {
            PsiElement[] children = psiDirectory.getChildren();
            if (children.length != 1) {
                throw new IllegalStateException("Can contract only files and directories");
            }
            file = (RsFile) children[0];
            dir = psiDirectory;
        } else {
            throw new IllegalStateException("Can contract only files and directories");
        }

        PsiDirectory dst = dir.getParent();
        String fileName = dir.getName() + ".rs";
        file.setName(fileName);
        MoveFilesOrDirectoriesUtil.doMoveFile(file, dst);
        dir.delete();
    }

    @RequiredReadAction
    private static boolean isDirectoryMod(@Nonnull PsiElement element) {
        if (element instanceof RsFile) {
            RsFile rsFile = (RsFile) element;
            return RsConstants.MOD_RS_FILE.equals(rsFile.getName())
                && rsFile.getContainingDirectory() != null
                && rsFile.getContainingDirectory().getChildren().length == 1;
        }
        if (element instanceof PsiDirectory dir) {
            PsiElement[] children = dir.getChildren();
            return children.length == 1 && children[0] instanceof RsFile file && RsConstants.MOD_RS_FILE.equals(file.getName());
        }
        return false;
    }
}
