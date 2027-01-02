/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions.createFromUsage;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.editor.intention.preview.IntentionPreviewInfo;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.SmartPsiElementPointer;
import consulo.localize.LocalizeValue;
import consulo.navigation.NavigationRunner;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.RsBundle;
import org.rust.ide.intentions.RsElementBaseIntentionAction;
import org.rust.ide.utils.PsiInsertionPlace;
import org.rust.ide.utils.template.EditorExt;
import org.rust.ide.utils.template.RsTemplateBuilder;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.imports.ImportBridge;
import org.rust.lang.core.presentation.TypeRendering;
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.*;
import org.rust.lang.core.psi.ext.RsElement;
import org.rust.lang.core.psi.ext.RsMod;
import org.rust.lang.core.psi.ext.impl.*;
import org.rust.lang.core.psi.ext.impl.RsPathUtil;
import org.rust.lang.core.psi.ext.impl.RsStructLiteralFieldUtil;
import org.rust.lang.core.psi.impl.*;
import org.rust.lang.core.types.RsTypesUtil;
import org.rust.lang.core.types.ty.Ty;
import org.rust.lang.core.types.ty.TyUnknown;
import org.rust.openapiext.SmartPointerUtil;
import org.rust.openapiext.psi.PsiExtUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class CreateStructIntention extends RsElementBaseIntentionAction<CreateStructIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.CreateStructIntention";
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
        return RustLocalize.intentionCreateStructDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionCreateStructBefore(),
            RustLocalize.intentionCreateStructAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.family.name.create.struct"));
    }

    public static class Context {
        @Nonnull
        public final String name;
        @Nonnull
        public final RsStructLiteral structLiteral;
        @Nonnull
        public final RsMod targetMod;
        @Nonnull
        public final PsiInsertionPlace place;

        public Context(@Nonnull String name, @Nonnull RsStructLiteral structLiteral,
                        @Nonnull RsMod targetMod, @Nonnull PsiInsertionPlace place) {
            this.name = name;
            this.structLiteral = structLiteral;
            this.targetMod = targetMod;
            this.place = place;
        }
    }

    @Override
    public LocalizeValue getText(Context ctx) {
        return LocalizeValue.of(RsBundle.message("intention.name.create.struct", ctx.name));
    }

    @Override
    @Nullable
    public Context findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        RsPath path = RsElementUtil.contextStrict(element, RsPath.class);
        RsStructLiteral structLiteral = path != null ? RsElementUtil.contextStrict(path, RsStructLiteral.class) : null;
        if (structLiteral != null) {
            if (!structLiteral.getPath().equals(path)) return null;
            if (RsPathUtil.getResolveStatus(path) != PathResolveStatus.UNRESOLVED) return null;

            RsMod targetMod = CreateFromUsageUtils.getWritablePathMod(path);
            if (targetMod == null) return null;
            String name = path.getReferenceName();
            if (name == null) return null;
            PsiInsertionPlace place = PsiInsertionPlace.forItemInModBefore(targetMod, structLiteral);
            if (place == null) return null;

            return new Context(name, structLiteral, targetMod, place);
        }
        return null;
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        RsStructItem newStruct = buildStruct(project, ctx);
        if (newStruct == null) return;
        RsStructItem inserted = ctx.place.insert(newStruct);

        List<Ty> types = ctx.structLiteral.getStructLiteralBody().getStructLiteralFieldList().stream()
            .map(f -> f.getExpr() != null ? RsTypesUtil.getType(f.getExpr()) : null)
            .filter(t -> t != null)
            .collect(Collectors.toList());
        ImportBridge.importTypeReferencesFromTys(inserted, types);

        PsiDocumentManager.getInstance(project).doPostponedOperationsAndUnblockDocument(editor.getDocument());

        List<RsNamedFieldDecl> fields = inserted.getBlockFields() != null
            ? inserted.getBlockFields().getNamedFieldDeclList()
            : java.util.Collections.emptyList();
        List<SmartPsiElementPointer<RsNamedFieldDecl>> fieldPointers = fields.stream()
            .map(SmartPointerUtil::createSmartPointer)
            .collect(Collectors.toList());

        if (EditorExt.canRunTemplateFor(editor, inserted) && !fieldPointers.isEmpty()) {
            List<RsInferType> unknownTypes = RsElementUtil.descendantsOfType(inserted, RsInferType.class);
            RsTemplateBuilder tpl = EditorExt.newTemplateBuilder(editor, inserted);

            // Replace unknown types
            for (RsInferType inferType : unknownTypes) {
                tpl.replaceElement(inferType, (String) null);
            }

            // Replace field names
            for (SmartPsiElementPointer<RsNamedFieldDecl> fieldPtr : fieldPointers) {
                RsNamedFieldDecl field = fieldPtr.getElement();
                if (field == null) continue;
                PsiElement identifier = field.getIdentifier();
                if (identifier == null) continue;
                RsTemplateBuilder.TemplateVariable variable = tpl.introduceVariable(identifier);
                List<RsStructLiteralField> litFields = ctx.structLiteral.getStructLiteralBody().getStructLiteralFieldList();
                for (RsStructLiteralField litField : litFields) {
                    if (litField.getIdentifier() != null && litField.getIdentifier().getText().equals(identifier.getText())) {
                        variable.replaceElementWithVariable(litField.getIdentifier());
                        break;
                    }
                }
            }
            tpl.runInline();
        } else {
            NavigationRunner.navigate(inserted.getProject(), inserted, true);
        }
    }

    @Nullable
    private RsStructItem buildStruct(@Nonnull Project project, @Nonnull Context ctx) {
        RsPsiFactory factory = new RsPsiFactory(project);
        String visibility = CreateFromUsageUtils.getVisibility(ctx.targetMod, RsElementUtil.getContainingMod((RsElement) ctx.structLiteral));
        String fields = generateFields(ctx.structLiteral, visibility);
        return factory.tryCreateStruct(visibility + "struct " + ctx.name + fields);
    }

    @Nonnull
    @Override
    protected IntentionPreviewInfo generatePreview(@Nonnull IntentionContext previewContext) {
        return IntentionPreviewInfo.EMPTY;
    }

    @Nonnull
    public static String generateFields(@Nonnull RsStructLiteral structLiteral, @Nonnull String visibility) {
        List<RsStructLiteralField> fieldList = structLiteral.getStructLiteralBody().getStructLiteralFieldList();
        StringBuilder fieldsJoined = new StringBuilder();
        for (int i = 0; i < fieldList.size(); i++) {
            RsStructLiteralField f = fieldList.get(i);
            if (i > 0) fieldsJoined.append(",\n");
            String name = f.getReferenceName();
            RsExpr expr = f.getExpr();
            Ty type;
            if (expr != null) {
                type = RsTypesUtil.getType(expr);
            } else {
                RsPatBinding binding = RsStructLiteralFieldUtil.resolveToBinding(f);
                type = binding != null ? RsTypesUtil.getType(binding) : TyUnknown.INSTANCE;
            }
            fieldsJoined.append(visibility)
                .append(name)
                .append(": ")
                .append(TypeRendering.renderInsertionSafe(type, true, false, false));
        }
        return " {\n" + fieldsJoined + "\n}";
    }
}
