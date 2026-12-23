/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.move;

import consulo.annotation.access.RequiredReadAction;
import consulo.language.editor.refactoring.localize.RefactoringLocalize;
import consulo.language.editor.refactoring.util.CommonRefactoringUtil;
import consulo.project.Project;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.util.lang.ref.SimpleReference;
import consulo.language.psi.PsiDirectory;
import consulo.language.psi.PsiElement;
import consulo.language.editor.refactoring.move.MoveCallback;
import consulo.language.editor.refactoring.move.fileOrDirectory.MoveFilesOrDirectoriesProcessor;
import consulo.usage.UsageInfo;
import consulo.language.util.IncorrectOperationException;
import consulo.util.collection.MultiMap;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.ide.refactoring.move.common.ModToMove;
import org.rust.ide.refactoring.move.common.RsModDeclUsageInfo;
import org.rust.ide.refactoring.move.common.RsMoveCommonProcessor;
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.RsMod;
import org.rust.lang.core.psi.ext.RsElement;
import org.rust.lang.core.psi.ext.impl.RsModUtil;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import consulo.localize.LocalizeValue;
import org.rust.lang.core.psi.impl.*;

/**
 * See overview of move refactoring in comment for {@link RsMoveCommonProcessor}.
 */
public class RsMoveFilesOrDirectoriesProcessor extends MoveFilesOrDirectoriesProcessor {

    @Nonnull
    private final Project project;
    @Nonnull
    private final Set<RsFile> filesToMove;
    @Nonnull
    private List<ModToMove> elementsToMove;
    @Nonnull
    private final RsMoveCommonProcessor commonProcessor;
    @Nullable
    private final MoveCallback moveCallback;
    /**
     * Why the files cannot be moved, found with the conflicts; empty when they can.
     */
    @Nonnull
    private LocalizeValue myModDeclarationError = LocalizeValue.empty();

    public RsMoveFilesOrDirectoriesProcessor(
        @Nonnull Project project,
        @Nonnull PsiElement[] filesOrDirectoriesToMove,
        @Nonnull PsiDirectory newParent,
        @Nonnull RsMod targetMod,
        @Nullable MoveCallback moveCallback,
        @Nonnull Runnable doneCallback
    ) {
        super(project, filesOrDirectoriesToMove, newParent, true, true, true, null, doneCallback);
        this.project = project;
        this.moveCallback = moveCallback;

        this.filesToMove = Arrays.stream(filesOrDirectoriesToMove)
            .map(element -> {
                RsFile file = RsMoveFilesOrDirectoriesHandler.adjustForMove(element);
                if (file == null) {
                    throw new IllegalStateException("File or directory " + element + " can't be moved");
                }
                return file;
            })
            .collect(Collectors.toCollection(LinkedHashSet::new));

        this.elementsToMove = filesToMove.stream().map(ModToMove::new).collect(Collectors.toList());
        this.commonProcessor = new RsMoveCommonProcessor(project, new java.util.ArrayList<>(elementsToMove), targetMod);

        for (RsFile file : filesToMove) {
            String modName = file.getModName();
            if (modName == null) continue;
            if (RsModUtil.getChildModule(targetMod, modName) != null) {
                throw new IncorrectOperationException("Cannot move. Mod with same crate relative path already exists");
            }
        }
    }

    @Override
    @Nonnull
    public UsageInfo [] findUsages() {
        return commonProcessor.findUsages();
    }

    @Override
    @RequiredReadAction
    protected void collectConflicts(
        @Nonnull SimpleReference<UsageInfo[]> refUsages,
        @Nonnull MultiMap<PsiElement, LocalizeValue> conflicts
    ) {
        UsageInfo[] usages = refUsages.get();
        myModDeclarationError = checkSingleModDeclaration(usages);
        if (myModDeclarationError.isNotEmpty()) {
            return;
        }
        commonProcessor.collectConflicts(usages, conflicts);
    }

    @Override
    @RequiredUIAccess
    protected CompletableFuture<Boolean> preprocessUsagesAsync(
        @Nonnull SimpleReference<UsageInfo[]> refUsages,
        @Nonnull MultiMap<PsiElement, LocalizeValue> conflicts
    ) {
        LocalizeValue error = myModDeclarationError;
        if (error.isNotEmpty()) {
            CommonRefactoringUtil.showErrorMessage(RefactoringLocalize.errorTitle(), error, "refactoring.moveFile", project);
            return CompletableFuture.completedFuture(Boolean.FALSE);
        }
        return super.preprocessUsagesAsync(refUsages, conflicts);
    }

    /**
     * @return why the files cannot be moved, empty when they can
     */
    @Nonnull
    @RequiredReadAction
    private LocalizeValue checkSingleModDeclaration(@Nonnull UsageInfo[] usages) {
        Map<RsFile, List<RsModDeclUsageInfo>> modDeclarationsByFile = Arrays.stream(usages)
            .filter(u -> u instanceof RsModDeclUsageInfo)
            .map(u -> (RsModDeclUsageInfo) u)
            .collect(Collectors.groupingBy(RsModDeclUsageInfo::getFile));

        for (RsFile file : filesToMove) {
            List<RsModDeclUsageInfo> modDeclarations = modDeclarationsByFile.get(file);
            if (modDeclarations == null) {
                return LocalizeValue.localizeTODO("Can't move " + file.getName() + ".\nIt is not included in module tree");
            }
            if (modDeclarations.size() > 1) {
                return LocalizeValue.localizeTODO("Can't move " + file.getName() + ".\nIt is declared in more than one parent modules");
            }
        }
        return LocalizeValue.empty();
    }

    @Override
    protected void performRefactoring(@Nonnull UsageInfo [] usages) {
        List<RsModDeclUsageInfo> oldModDeclarations = Arrays.stream(usages)
            .filter(u -> u instanceof RsModDeclUsageInfo)
            .map(u -> (RsModDeclUsageInfo) u)
            .collect(Collectors.toList());

        commonProcessor.performRefactoring(usages, () -> {
            moveFilesAndModDeclarations(oldModDeclarations);
            return new java.util.ArrayList<>(elementsToMove);
        });
        if (moveCallback != null) {
            runAfterRefactoring(moveCallback::refactoringCompleted);
        }
    }

    private void moveFilesAndModDeclarations(@Nonnull List<RsModDeclUsageInfo> oldModDeclarations) {
        moveModDeclaration(oldModDeclarations);
        super.performRefactoring(new UsageInfo[0]);

        for (RsFile file : filesToMove) {
            String crateRelativePath = file.getCrateRelativePath();
            if (crateRelativePath == null || crateRelativePath.isEmpty()) {
                throw new IllegalStateException(
                    file.getName() + " had correct crateRelativePath before moving mod-declaration, but empty/null after move"
                );
            }
        }
    }

    private void moveModDeclaration(@Nonnull List<RsModDeclUsageInfo> oldModDeclarationsAll) {
        RsPsiFactory psiFactory = new RsPsiFactory(project);
        Map<RsFile, List<RsModDeclUsageInfo>> grouped = oldModDeclarationsAll.stream()
            .collect(Collectors.groupingBy(RsModDeclUsageInfo::getFile));

        for (Map.Entry<RsFile, List<RsModDeclUsageInfo>> entry : grouped.entrySet()) {
            RsModDeclItem oldModDeclaration = entry.getValue().get(0).getElement();
            commonProcessor.updateMovedItemVisibility(oldModDeclaration);
            PsiElement newModDeclaration = oldModDeclaration.copy();
            oldModDeclaration.delete();
            RsMoveProcessorUtils.insertModDecl((RsMod) commonProcessor.getTargetMod(), psiFactory, newModDeclaration);
        }
    }
}
