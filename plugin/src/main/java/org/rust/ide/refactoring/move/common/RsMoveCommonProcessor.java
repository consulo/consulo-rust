/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */
package org.rust.ide.refactoring.move.common;

import consulo.annotation.access.RequiredReadAction;
import consulo.application.ReadAction;
import consulo.application.progress.ProgressManager;
import consulo.component.ProcessCanceledException;
import consulo.language.editor.refactoring.RefactoringBundle;
import consulo.language.editor.refactoring.localize.RefactoringLocalize;
import consulo.language.impl.psi.DummyHolder;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiReference;
import consulo.language.psi.scope.GlobalSearchScope;
import consulo.language.psi.search.ReferencesSearch;
import consulo.language.util.IncorrectOperationException;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.usage.UsageInfo;
import consulo.util.collection.MultiMap;
import consulo.util.dataholder.Key;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.ide.fixes.MakePublicFix;
import org.rust.lang.core.imports.RsImportHelper;
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.RsElement;
import org.rust.lang.core.psi.ext.RsItemElement;
import org.rust.lang.core.psi.ext.RsMacroDefinitionBase;
import org.rust.lang.core.psi.ext.RsMod;
import org.rust.lang.core.psi.ext.RsQualifiedNamedElement;
import org.rust.lang.core.psi.ext.RsVisibility;
import org.rust.lang.core.psi.ext.impl.RsElementUtil;
import org.rust.lang.core.psi.ext.impl.RsPathUtil;
import org.rust.lang.core.psi.impl.RsCodeFragmentFactory;
import org.rust.lang.core.psi.impl.RsFile;
import org.rust.lang.core.psi.impl.RsPsiFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class RsMoveCommonProcessor {

    private static final Key<RsElement> RS_PATH_OLD_BEFORE_MOVE_KEY = Key.create("RS_PATH_OLD_BEFORE_MOVE_KEY");
    private static final Key<RsQualifiedNamedElement> RS_TARGET_BEFORE_MOVE_KEY = Key.create("RS_TARGET_BEFORE_MOVE_KEY");

    @Nonnull
    private final Project project;
    @Nonnull
    private List<ElementToMove> elementsToMove;
    @Nonnull
    private final RsMod targetMod;
    @Nonnull
    private final RsPsiFactory psiFactory;
    @Nonnull
    private final RsCodeFragmentFactory codeFragmentFactory;
    @Nonnull
    private final RsMod sourceMod;
    @Nonnull
    private final RsMovePathHelper pathHelper;
    @Nonnull
    private final RsMoveTraitMethodsProcessor traitMethodsProcessor;

    private RsMoveConflictsDetector conflictsDetector;
    private List<RsMoveReferenceInfo> outsideReferences;

    public RsMoveCommonProcessor(
        @Nonnull Project project,
        @Nonnull List<ElementToMove> elementsToMove,
        @Nonnull RsMod targetMod
    ) {
        this.project = project;
        this.elementsToMove = elementsToMove;
        this.targetMod = targetMod;
        this.psiFactory = new RsPsiFactory(project);
        this.codeFragmentFactory = new RsCodeFragmentFactory(project);

        if (elementsToMove.isEmpty()) {
            throw new IncorrectOperationException("No items to move");
        }

        Set<RsMod> sourceMods = elementsToMove.stream()
            .map(e -> RsMoveUtil.getContainingModStrict(e.getElement()))
            .collect(Collectors.toSet());
        if (sourceMods.size() != 1) {
            throw new IllegalStateException("Elements to move must belong to single parent mod");
        }
        this.sourceMod = sourceMods.iterator().next();

        if (targetMod == sourceMod) {
            throw new IncorrectOperationException("Source and destination modules should be different");
        }

        this.pathHelper = new RsMovePathHelper(project, targetMod);
        this.traitMethodsProcessor = new RsMoveTraitMethodsProcessor(psiFactory, sourceMod, targetMod, pathHelper);
    }

    @Nonnull
    public RsMod getTargetMod() {
        return targetMod;
    }

    @Nonnull
    @RequiredReadAction
    public RsMoveUsageInfo[] findUsages() {
        List<PsiReference> referencesDirect = findDirectInsideReferences();
        List<PsiReference> referencesIndirect = findIndirectInsideReferences();
        List<PsiReference> all = new ArrayList<>(referencesDirect);
        all.addAll(referencesIndirect);

        return all.stream()
            .map(this::createMoveUsageInfo)
            .filter(Objects::nonNull)
            .sorted(Comparator.comparing(
                u -> u.getRsElement().getContainingMod().getCrateRelativePath() + ":" + u.getRsElement().getStartOffsetInParent()
            ))
            .toArray(RsMoveUsageInfo[]::new);
    }

    @Nonnull
    private List<PsiReference> findDirectInsideReferences() {
        List<PsiReference> result = new ArrayList<>();
        for (ElementToMove element : elementsToMove) {
            result.addAll(ReferencesSearch.search(element.getElement(), GlobalSearchScope.projectScope(project)).findAll());
        }
        return result;
    }

    @Nonnull
    private List<PsiReference> findIndirectInsideReferences() {
        List<RsPath> paths = RsMoveUtil.movedElementsShallowDescendantsOfType(elementsToMove, RsPath.class, false);
        return paths.stream()
            .filter(path -> {
                if (RsElementUtil.ancestorStrict(path, RsUseGroup.class) != null || path.getPath() != null) return false;
                PsiElement target = path.getReference() != null ? path.getReference().resolve() : null;
                if (target == null) return false;
                if (elementsToMove.stream().anyMatch(e -> e instanceof ItemToMove itemToMove && itemToMove.getItem() == target)) return false;
                return RsMoveUtil.isInsideMovedElements(target, elementsToMove);
            })
            .map(path -> path.getReference())
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
    }

    @Nullable
    @RequiredReadAction
    private RsMoveUsageInfo createMoveUsageInfo(@Nonnull PsiReference reference) {
        PsiElement element = reference.getElement();
        PsiElement target = reference.resolve();
        if (target == null) return null;

        if (element instanceof RsModDeclItem modDeclItem && target instanceof RsFile file) {
            return new RsModDeclUsageInfo(modDeclItem, file);
        }
        if (element instanceof RsPath path && target instanceof RsQualifiedNamedElement qNamedElem) {
            return new RsPathUsageInfo(path, reference, qNamedElem);
        }
        return null;
    }

    public boolean preprocessUsages(
        @Nonnull UsageInfo[] usages,
        @Nonnull MultiMap<PsiElement, consulo.localize.LocalizeValue> conflicts
    ) {
        LocalizeValue title = LocalizeValue.localizeTODO(RefactoringBundle.message("refactoring.preprocess.usages.progress"));
        try {
            org.rust.openapiext.OpenApiUtil.computeWithCancelableProgress(project, title, () -> {
                ReadAction.run(() -> {
                    outsideReferences = collectOutsideReferences();
                    List<RsMoveReferenceInfo> insideReferences = preprocessInsideReferences(usages);
                    traitMethodsProcessor.preprocessOutsideReferences(conflicts, elementsToMove);
                    traitMethodsProcessor.preprocessInsideReferences(conflicts, elementsToMove);

                    if (!org.rust.openapiext.OpenApiUtil.isUnitTestMode()) {
                        ProgressManager.getInstance().getProgressIndicator()
                            .setText(RefactoringLocalize.detectingPossibleConflicts());
                    }

                    conflictsDetector = new RsMoveConflictsDetector(conflicts, elementsToMove, sourceMod, targetMod);
                    conflictsDetector.detectOutsideReferencesVisibilityProblems(outsideReferences);
                    conflictsDetector.detectInsideReferencesVisibilityProblems(insideReferences);
                    conflictsDetector.checkImpls();
                });
                return null;
            });
            return true;
        } catch (ProcessCanceledException e) {
            return false;
        }
    }

    @Nonnull
    private List<RsMoveReferenceInfo> collectOutsideReferences() {
        List<RsMoveReferenceInfo> references = new ArrayList<>();
        for (RsPath path : RsMoveUtil.movedElementsDeepDescendantsOfType(elementsToMove, RsPath.class)) {
            if (path.getContainingFile() == sourceMod.getContainingFile()) {
                path.putCopyableUserData(RS_PATH_OLD_BEFORE_MOVE_KEY, path);
            }

            if (path.getParent() instanceof RsVisRestriction) continue;
            if (path.getContainingMod() != sourceMod
                && !RsMoveUtil.isAbsolute(path)
                && !RsMoveUtil.startsWithSuper(path)
            ) continue;
            if (!RsMoveUtil.isSimplePath(path)) continue;
            if (!checkMacroCallPath(path)) continue;
            if (RsElementUtil.ancestorStrict(path, RsUseGroup.class) != null) continue;

            PsiElement resolved = path.getReference() != null ? path.getReference().resolve() : null;
            if (!(resolved instanceof RsQualifiedNamedElement)) continue;
            RsQualifiedNamedElement target = (RsQualifiedNamedElement) resolved;

            if (RsMoveUtil.isInsideMovedElements(target, elementsToMove)) continue;

            RsMoveReferenceInfo reference = createOutsideReferenceInfo(path, target);
            if (reference != null) {
                references.add(reference);
            }
        }
        for (RsPatIdent patIdent : RsMoveUtil.movedElementsShallowDescendantsOfType(elementsToMove, RsPatIdent.class, true)) {
            patIdent.putCopyableUserData(RS_PATH_OLD_BEFORE_MOVE_KEY, patIdent);
            if (!(patIdent.getPatBinding().getReference().resolve() instanceof RsQualifiedNamedElement target)) continue;
            if (!(target instanceof RsStructItem) && !(target instanceof RsEnumVariant) && !(target instanceof RsConstant)) continue;
            RsMoveReferenceInfo reference = createOutsideReferenceInfo(patIdent, target);
            if (reference != null) {
                references.add(reference);
            }
        }
        return references;
    }

    private boolean checkMacroCallPath(@Nonnull RsPath path) {
        if (!(path.getParent() instanceof RsMacroCall)) return true;
        PsiElement resolved = path.getReference() != null ? path.getReference().resolve() : null;
        if (!(resolved instanceof RsMacroDefinitionBase)) return false;
        Object targetCrate = ((RsMacroDefinitionBase) resolved).getContainingCrate();
        return targetCrate != sourceMod.getContainingCrate() && resolved != targetMod.getContainingCrate();
    }

    @Nullable
    @RequiredReadAction
    private RsMoveReferenceInfo createOutsideReferenceInfo(@Nonnull RsElement pathOriginal, @Nonnull RsQualifiedNamedElement target) {
        RsPath path = RsMoveUtil.convertFromPathOriginal(pathOriginal, codeFragmentFactory);

        if (path.getContainingMod() == sourceMod && RsMoveUtil.getContainingModStrict(target) == targetMod) {
            String name = target.getName();
            if (name != null) {
                RsPath pathNew = RsMoveUtil.toRsPath(name, psiFactory);
                if (pathNew != null) {
                    return new RsMoveReferenceInfo(path, pathOriginal, pathNew, pathNew, target, true);
                }
            }
        }

        if (RsMoveUtil.isAbsolute(path)) {
            PsiElement basePathTarget = RsPathUtil.basePath(path).getReference() != null ? RsPathUtil.basePath(path).getReference().resolve() : null;
            if (basePathTarget instanceof RsMod) {
                RsMod basePathMod = (RsMod) basePathTarget;
                if (basePathMod.getCrateRoot() != sourceMod.getCrateRoot() && basePathMod.getCrateRoot() != targetMod.getCrateRoot()) {
                    return null;
                }
            }

            RsPath pathNew = RsMoveUtil.toRsPath(RsMoveUtil.getTextNormalized(path), codeFragmentFactory, targetMod);
            if (pathNew != null && RsMoveUtil.resolvesToAndAccessible(pathNew, target)) return null;
        }

        RsPath pathNewFallback;
        if (path.getContainingMod() == sourceMod) {
            String qualifiedName = target.getQualifiedNameRelativeTo(targetMod);
            pathNewFallback = qualifiedName != null ? RsMoveUtil.toRsPath(qualifiedName, codeFragmentFactory, targetMod) : null;
        } else {
            String qualifiedName = target.getQualifiedNameInCrate(targetMod);
            pathNewFallback = qualifiedName != null ? RsMoveUtil.toRsPathInEmptyTmpMod(qualifiedName, codeFragmentFactory, psiFactory, targetMod) : null;
        }
        String importPath = RsImportHelper.findPath(targetMod, target);
        RsPath pathNewAccessible = importPath != null
            ? RsMoveUtil.toRsPathInEmptyTmpMod(importPath, codeFragmentFactory, psiFactory, targetMod) : null;

        return new RsMoveReferenceInfo(path, pathOriginal, pathNewAccessible, pathNewFallback, target);
    }

    @Nonnull
    @RequiredReadAction
    private List<RsMoveReferenceInfo> preprocessInsideReferences(@Nonnull UsageInfo[] usages) {
        List<RsPathUsageInfo> pathUsages = Arrays.stream(usages)
            .filter(u -> u instanceof RsPathUsageInfo)
            .map(u -> (RsPathUsageInfo) u)
            .collect(Collectors.toList());

        for (RsPathUsageInfo usage : pathUsages) {
            usage.setReferenceInfo(createInsideReferenceInfo(usage.getElement(), usage.getTarget()));
        }

        List<RsMoveReferenceInfo> originalReferences =
            pathUsages.stream().map(RsPathUsageInfo::getReferenceInfo).collect(Collectors.toList());

        for (RsPathUsageInfo usage : pathUsages) {
            RsMoveReferenceInfo converted = convertToFullReference(usage.getReferenceInfo());
            if (converted != null) {
                usage.setReferenceInfo(converted);
            }

            RsQualifiedNamedElement target = usage.getReferenceInfo().getTarget();
            target.putCopyableUserData(RS_TARGET_BEFORE_MOVE_KEY, target);
        }
        return originalReferences;
    }

    @Nonnull
    @RequiredReadAction
    private RsMoveReferenceInfo createInsideReferenceInfo(@Nonnull RsPath pathOriginal, @Nonnull RsQualifiedNamedElement target) {
        RsPath path = RsMoveUtil.convertFromPathOriginal(pathOriginal, codeFragmentFactory);

        boolean isSelfReference = RsMoveUtil.isInsideMovedElements(pathOriginal, elementsToMove);
        if (isSelfReference && path.getContainingMod() == sourceMod) {
            if (RsMoveUtil.getContainingModStrict(target) == sourceMod) {
                String name = target.getName();
                if (name != null) {
                    RsPath pathNew = RsMoveUtil.toRsPath(name, codeFragmentFactory, targetMod);
                    if (pathNew != null) return new RsMoveReferenceInfo(path, pathOriginal, pathNew, pathNew, target);
                }
            } else {
                String pathOldAbsolute = RsImportHelper.findPath(path, target);
                if (pathOldAbsolute != null) {
                    String sourceModPrefix = "crate" + sourceMod.getCrateRelativePath() + "::";
                    if (pathOldAbsolute.startsWith(sourceModPrefix)) {
                        String pathRelativeToSourceMod = pathOldAbsolute.substring(sourceModPrefix.length());
                        RsPath pathNew = RsMoveUtil.toRsPath(pathRelativeToSourceMod, codeFragmentFactory, targetMod);
                        return new RsMoveReferenceInfo(path, pathOriginal, pathNew, pathNew, target);
                    }
                }
            }
        }

        RsPath pathNewAccessible = pathHelper.findPathAfterMove(path, target);
        RsPath pathNewFallback = null;
        String targetModPath = targetMod.getQualifiedNameRelativeTo(path.getContainingMod());
        if (targetModPath != null) {
            String targetName = target.getName();
            if (targetName != null) {
                String pathNewFallbackText = targetModPath + "::" + targetName;
                RsElement context = path.getContext() instanceof RsElement ? (RsElement) path.getContext() : path;
                pathNewFallback = RsMoveUtil.toRsPath(pathNewFallbackText, codeFragmentFactory, context);
            }
        }
        return new RsMoveReferenceInfo(path, pathOriginal, pathNewAccessible, pathNewFallback, target);
    }

    @Nullable
    @RequiredReadAction
    private RsMoveReferenceInfo convertToFullReference(@Nonnull RsMoveReferenceInfo reference) {
        if (RsMoveUtil.isSimplePath(reference.getPathOld()) || reference.isInsideUseDirective()) return null;

        PsiElement current = reference.getPathOldOriginal();
        RsPath pathOldOriginal = null;
        while (current instanceof RsPath) {
            if (RsMoveUtil.isSimplePath((RsPath) current)) {
                pathOldOriginal = (RsPath) current;
                break;
            }
            current = current.getParent();
        }
        if (pathOldOriginal == null) return null;

        RsPath pathOld = RsMoveUtil.convertFromPathOriginal(pathOldOriginal, codeFragmentFactory);
        if (!RsMoveUtil.getTextNormalized(pathOld).startsWith(RsMoveUtil.getTextNormalized(reference.getPathOld()))) {
            RsMoveUtil.LOG.error("Expected '" + pathOld.getText() + "' to start with '" + reference.getPathOld().getText() + "'");
            return null;
        }

        if (pathOld.getContainingFile() instanceof DummyHolder) {
            RsMoveUtil.LOG.error("Path '" + pathOld.getText() + "' is inside dummy holder");
        }
        PsiElement resolved = pathOld.getReference() != null ? pathOld.getReference().resolve() : null;
        if (!(resolved instanceof RsQualifiedNamedElement)) return null;
        RsQualifiedNamedElement target = (RsQualifiedNamedElement) resolved;

        RsPath pathNewAccessible = reference.getPathNewAccessible() != null ? convertPathToFull(pathOld, reference, reference.getPathNewAccessible()) : null;
        RsPath pathNewFallback = reference.getPathNewFallback() != null ? convertPathToFull(pathOld, reference, reference.getPathNewFallback()) : null;

        return new RsMoveReferenceInfo(pathOld, pathOldOriginal, pathNewAccessible, pathNewFallback, target);
    }

    @Nullable
    @RequiredReadAction
    private RsPath convertPathToFull(@Nonnull RsPath pathOld, @Nonnull RsMoveReferenceInfo reference, @Nonnull RsPath path) {
        String pathFullText = RsMoveUtil.getTextNormalized(pathOld)
            .replaceFirst(RsMoveUtil.getTextNormalized(reference.getPathOld()), RsMoveUtil.getTextNormalized(path));
        RsPath pathFull = RsMoveUtil.toRsPath(pathFullText, codeFragmentFactory, path);
        if (pathFull != null && pathFull.getContainingFile() instanceof DummyHolder) {
            RsMoveUtil.LOG.error("Path '" + pathFull.getText() + "' is inside dummy holder");
        }
        return pathFull;
    }

    @RequiredReadAction
    public void performRefactoring(@Nonnull UsageInfo[] usages, @Nonnull Supplier<List<ElementToMove>> moveElements) {
        updateOutsideReferencesInVisRestrictions();

        elementsToMove = moveElements.get();
        Map<RsElement, RsElement> pathMapping = createMapping(RS_PATH_OLD_BEFORE_MOVE_KEY, RsElement.class);

        RsMoveRetargetReferencesProcessor retargetProcessor = new RsMoveRetargetReferencesProcessor(project, sourceMod, targetMod);
        restoreOutsideReferenceInfosAfterMove(pathMapping);
        retargetProcessor.retargetReferences(outsideReferences);

        traitMethodsProcessor.addTraitImportsForOutsideReferences(elementsToMove);
        traitMethodsProcessor.addTraitImportsForInsideReferences();

        List<RsMoveReferenceInfo> insideReferences = Arrays.stream(usages)
            .filter(u -> u instanceof RsPathUsageInfo)
            .map(u -> ((RsPathUsageInfo) u).getReferenceInfo())
            .collect(Collectors.toList());
        updateInsideReferenceInfosIfNeeded(insideReferences, pathMapping);
        retargetProcessor.retargetReferences(insideReferences);
        retargetProcessor.optimizeImports();
    }

    private void updateOutsideReferencesInVisRestrictions() {
        for (RsVisRestriction visRestriction : RsMoveUtil.movedElementsDeepDescendantsOfType(elementsToMove, RsVisRestriction.class)) {
            RsMoveUtil.updateScopeIfNecessary(visRestriction, psiFactory, targetMod);
        }
    }

    private void restoreOutsideReferenceInfosAfterMove(@Nonnull Map<RsElement, RsElement> pathMapping) {
        for (RsMoveReferenceInfo reference : outsideReferences) {
            restorePathOldAfterMove(reference, pathMapping);
        }
    }

    @RequiredReadAction
    private void updateInsideReferenceInfosIfNeeded(
        @Nonnull List<RsMoveReferenceInfo> references,
        @Nonnull Map<RsElement, RsElement> pathMapping
    ) {
        Map<RsQualifiedNamedElement, RsQualifiedNamedElement> targetMapping = createMapping(RS_TARGET_BEFORE_MOVE_KEY, RsQualifiedNamedElement.class);
        for (RsMoveReferenceInfo reference : references) {
            restorePathOldAfterMove(reference, pathMapping);

            RsQualifiedNamedElement targetRestored = targetMapping.get(reference.getTarget());
            if (targetRestored != null) {
                reference.setTarget(targetRestored);
            } else if (reference.getTarget().getContainingFile() instanceof DummyHolder) {
                RsMoveUtil.LOG.error("Can't restore target " + reference.getTarget()
                    + " for reference '" + reference.getPathOldOriginal().getText() + "' after move");
            }
        }
    }

    @Nonnull
    private <T extends RsElement> Map<T, T> createMapping(@Nonnull Key<T> key, @Nonnull Class<T> aClass) {
        Map<T, T> result = new HashMap<>();
        for (T element : RsMoveUtil.movedElementsShallowDescendantsOfType(elementsToMove, aClass, true)) {
            T elementOld = element.getCopyableUserData(key);
            if (elementOld == null) continue;
            element.putCopyableUserData(key, null);
            result.put(elementOld, element);
        }
        return result;
    }

    private void restorePathOldAfterMove(@Nonnull RsMoveReferenceInfo reference, @Nonnull Map<RsElement, RsElement> pathMapping) {
        RsElement restored = pathMapping.get(reference.getPathOldOriginal());
        if (restored == null) return;
        reference.setPathOldOriginal(restored);
        reference.setPathOld(RsMoveUtil.convertFromPathOriginal(restored, codeFragmentFactory));
    }

    public void updateMovedItemVisibility(@Nonnull RsItemElement item) {
        RsVisibility visibility = item.getVisibility();
        if (visibility instanceof RsVisibility.Private) {
            if (conflictsDetector != null && conflictsDetector.getItemsToMakePublic().contains(item)) {
                String itemName = item.getName();
                PsiFile containingFile = item.getContainingFile();
                var fix = MakePublicFix.createIfCompatible(item, itemName, false);
                if (fix != null) {
                    fix.invoke(project, null, containingFile);
                }
            }
        } else if (visibility instanceof RsVisibility.Restricted) {
            RsVis vis = item.getVis();
            if (vis != null && vis.getVisRestriction() != null) {
                RsMoveUtil.updateScopeIfNecessary(vis.getVisRestriction(), psiFactory, targetMod);
            }
        }
        // RsVisibility.Public -> already public, keep as is
    }
}
