/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.application.ApplicationManager;
import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.CodeInsightUtilCore;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.editor.intention.preview.IntentionPreviewInfo;
import consulo.language.editor.template.macro.CompleteMacro;
import consulo.language.editor.template.macro.MacroCallNode;
import consulo.language.psi.PsiElement;
import consulo.language.psi.SmartPsiElementPointer;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import org.rust.RsBundle;
import org.rust.ide.fixes.AddGenericArguments;
import org.rust.ide.refactoring.implementMembers.ImplementMembersImpl;
import org.rust.ide.utils.PsiInsertionPlace;
import org.rust.ide.utils.template.EditorExt;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.*;
import org.rust.lang.core.psi.ext.RsElement;
import org.rust.lang.core.psi.ext.impl.*;
import org.rust.lang.core.psi.ext.impl.RsTraitRefUtil;
import org.rust.lang.core.psi.impl.*;
import org.rust.lang.core.types.BoundElement;
import org.rust.openapiext.OpenApiUtil;
import org.rust.openapiext.SmartPointerUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class AddImplTraitIntention extends RsElementBaseIntentionAction<AddImplTraitIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.AddImplTraitIntention";
    }

    @Override
    @Nonnull
    public Language getLanguage() {
        return RsLanguage.INSTANCE;
    }

    @Override
    @Nonnull
    public LocalizeValue[] getGroupPath() {
        return new LocalizeValue[0];
    }

    @Override
    @Nonnull
    public LocalizeValue getDescription() {
        return RustLocalize.intentionAddImplTraitDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionAddImplTraitBefore(),
            RustLocalize.intentionAddImplTraitAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.implement.trait"));
    }

    public static class Context {
        public final RsStructOrEnumItemElement type;
        public final String typeName;
        public final PsiInsertionPlace placeForImpl;

        public Context(RsStructOrEnumItemElement type, String typeName, PsiInsertionPlace placeForImpl) {
            this.type = type;
            this.typeName = typeName;
            this.placeForImpl = placeForImpl;
        }
    }

    @Override
    public Context findApplicableContext(Project project, Editor editor, PsiElement element) {
        RsStructOrEnumItemElement struct = RsPsiJavaUtil.ancestorStrict(element, RsStructOrEnumItemElement.class);
        if (struct == null) return null;
        String typeName = struct.getName();
        if (typeName == null) return null;
        PsiInsertionPlace placeForImpl = PsiInsertionPlace.forItemInTheScopeOf(struct);
        if (placeForImpl == null) return null;
        return new Context(struct, typeName, placeForImpl);
    }

    @Override
    public void invoke(Project project, Editor editor, Context ctx) {
        RsImplItem newImpl = new RsPsiFactory(project).createTraitImplItem(
            ctx.typeName,
            "T",
            ctx.type.getTypeParameterList(),
            ctx.type.getWhereClause()
        );

        RsImplItem insertedImpl = (RsImplItem) ctx.placeForImpl.insert(newImpl);
        RsTraitRef traitRef = insertedImpl.getTraitRef();
        if (traitRef == null) return;
        RsPath traitName = traitRef.getPath();
        if (traitName == null) return;

        SmartPsiElementPointer<RsImplItem> implPtr = OpenApiUtil.createSmartPointer(insertedImpl);
        EditorExt.newTemplateBuilder(editor, insertedImpl)
            .replaceElement(traitName, new MacroCallNode(new CompleteMacro()))
            .withDisabledDaemonHighlighting()
            .runInline(() -> {
                RsImplItem implCurrent = implPtr.getElement();
                if (implCurrent != null) {
                    ApplicationManager.getApplication().runWriteAction(() -> {
                        afterTraitNameEntered(implCurrent, editor);
                    });
                }
            });
    }

    private void afterTraitNameEntered(RsImplItem impl, Editor editor) {
        RsTraitRef traitRef = impl.getTraitRef();
        if (traitRef == null) return;
        Object trait = RsTraitRefUtil.resolveToBoundTrait(traitRef);
        if (trait == null) return;

        List<SmartPsiElementPointer<RsElement>> insertedGenericArgumentsPtr = null;
        if (!RsGenericDeclarationUtil.getRequiredGenericParameters((RsTraitItem) ((BoundElement<?>) trait).getElement()).isEmpty()) {
            List<RsElement> args = AddGenericArguments.insertGenericArgumentsIfNeeded(traitRef.getPath());
            if (args != null) {
                insertedGenericArgumentsPtr = args.stream()
                    .map(org.rust.openapiext.SmartPointerUtil::createSmartPointer)
                    .collect(Collectors.toList());
            }
        }

        ImplementMembersImpl.generateMissingTraitMembers(impl, traitRef, editor);

        RsImplItem restoredImpl = CodeInsightUtilCore.forcePsiPostprocessAndRestoreElement(impl);
        if (restoredImpl == null) return;
        showGenericArgumentsTemplate(editor, restoredImpl, insertedGenericArgumentsPtr);
    }

    private void showGenericArgumentsTemplate(
        Editor editor,
        RsImplItem impl,
        List<SmartPsiElementPointer<RsElement>> insertedGenericArgumentsPtr
    ) {
        if (insertedGenericArgumentsPtr == null) return;

        List<RsPathType> insertedGenericArguments = new ArrayList<>();
        for (SmartPsiElementPointer<RsElement> ptr : insertedGenericArgumentsPtr) {
            RsElement el = ptr.getElement();
            if (el instanceof RsPathType) {
                insertedGenericArguments.add((RsPathType) el);
            }
        }

        if (insertedGenericArguments.isEmpty()) return;

        RsMembers members = impl.getMembers();
        if (members == null) return;

        List<RsPath> allPaths = RsPsiJavaUtil.descendantsOfType(members, RsPath.class);
        Map<String, List<RsPath>> pathTypes = new LinkedHashMap<>();
        for (RsPath path : allPaths) {
            if ((path.getParent() instanceof RsPathType || path.getParent() instanceof RsPathExpr)
                && !path.getHasColonColon() && path.getPath() == null && path.getTypeQual() == null) {
                String refName = path.getReferenceName();
                if (refName != null) {
                    pathTypes.computeIfAbsent(refName, k -> new ArrayList<>()).add(path);
                }
            }
        }

        Map<RsPathType, List<RsPath>> typeToUsage = new LinkedHashMap<>();
        for (RsPathType ty : insertedGenericArguments) {
            String refName = ty.getPath().getReferenceName();
            List<RsPath> usages = refName != null ? pathTypes.getOrDefault(refName, List.of()) : List.of();
            typeToUsage.put(ty, usages);
        }

        var tpl = EditorExt.newTemplateBuilder(editor, impl);
        for (Map.Entry<RsPathType, List<RsPath>> entry : typeToUsage.entrySet()) {
            var variable = tpl.introduceVariable(entry.getKey());
            for (RsPath usage : entry.getValue()) {
                variable.replaceElementWithVariable(usage);
            }
        }
        tpl.withExpressionsHighlighting();
        tpl.withDisabledDaemonHighlighting();
        tpl.runInline();
    }

    // No intention preview because user has to choose trait manually
    @Override
    protected IntentionPreviewInfo generatePreview(@Nonnull IntentionContext previewContext) {
        return IntentionPreviewInfo.EMPTY;
    }
}
