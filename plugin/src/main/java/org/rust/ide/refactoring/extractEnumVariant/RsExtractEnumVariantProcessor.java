/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.extractEnumVariant;

import consulo.codeEditor.Editor;
import consulo.project.Project;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.SmartPointerManager;
import consulo.language.psi.SmartPsiElementPointer;
import consulo.language.psi.search.ReferencesSearch;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.language.editor.refactoring.BaseRefactoringProcessor;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.usage.BaseUsageViewDescriptor;
import consulo.usage.UsageInfo;
import consulo.usage.UsageViewDescriptor;
import jakarta.annotation.Nonnull;
import org.rust.RsBundle;
import org.rust.ide.refactoring.ExtractSubsetUtils;
import org.rust.ide.refactoring.RsInPlaceVariableIntroducer;
import org.rust.ide.utils.GenericConstraints;
import org.rust.lang.core.imports.RsImportHelper;
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.*;

import java.util.*;
import java.util.stream.Collectors;
import org.rust.lang.core.psi.ext.impl.RsEnumVariantUtil;
import consulo.document.util.TextRange;
import consulo.localize.LocalizeValue;
import org.rust.lang.core.psi.impl.*;

public class RsExtractEnumVariantProcessor extends BaseRefactoringProcessor {
    @Nonnull
    private final Editor myEditor;
    @Nonnull
    private final RsEnumVariant myCtx;

    public static final Set<String> TRANSITIVE_ATTRIBUTES = new HashSet<>(Arrays.asList("derive", "repr"));

    public RsExtractEnumVariantProcessor(@Nonnull Project project, @Nonnull Editor editor, @Nonnull RsEnumVariant ctx) {
        super(project);
        myEditor = editor;
        myCtx = ctx;
    }

    @Nonnull
    @Override
    protected UsageInfo[] findUsages() {
        return ReferencesSearch.search(myCtx).findAll().stream()
            .map(UsageInfo::new)
            .toArray(UsageInfo[]::new);
    }

    @Override
    protected void performRefactoring(@Nonnull UsageInfo[] usages) {
        Project project = myCtx.getProject();
        RsPsiFactory factory = new RsPsiFactory(project);

        String name = myCtx.getName();
        if (name == null) return;

        RsTupleFields tupleFields = myCtx.getTupleFields();
        RsBlockFields blockFields = myCtx.getBlockFields();
        boolean isTuple = tupleFields != null;

        PsiElement toBeReplaced = isTuple ? tupleFields : blockFields;
        if (toBeReplaced == null) return;

        List<RsTypeReference> typeReferences;
        if (isTuple) {
            typeReferences = tupleFields.getTupleFieldDeclList().stream()
                .map(RsTupleFieldDecl::getTypeReference)
                .collect(Collectors.toList());
        } else {
            typeReferences = blockFields.getNamedFieldDeclList().stream()
                .map(RsNamedFieldDecl::getTypeReference)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        }

        List<RsReferenceElement> occurrences = new ArrayList<>();
        for (UsageInfo usage : usages) {
            PsiElement reference = usage.getElement();
            if (reference == null) continue;
            PsiElement occurrence = replaceUsage(reference, name, factory, isTuple, toBeReplaced);
            if (occurrence instanceof RsReferenceElement) {
                occurrences.add((RsReferenceElement) occurrence);
            }
        }

        RsEnumItem enumItem = RsEnumVariantUtil.getParentEnum(myCtx);
        GenericConstraints genericConstraints = GenericConstraints.create(myCtx)
            .filterByTypeReferences(typeReferences);

        String typeParametersText = genericConstraints.buildTypeParameters();
        String whereClause = genericConstraints.buildWhereClause();
        List<RsOuterAttr> attributes = ExtractSubsetUtils.findTransitiveAttributes(enumItem, TRANSITIVE_ATTRIBUTES);

        String vis = enumItem.getVis() != null ? enumItem.getVis().getText() : null;
        String formattedVis = vis == null ? "" : vis + " ";

        // Add pub to fields
        List<? extends RsFieldDecl> decls;
        if (isTuple) {
            decls = tupleFields.getTupleFieldDeclList();
        } else {
            decls = blockFields.getNamedFieldDeclList();
        }
        for (RsFieldDecl decl : decls) {
            if (decl.getVis() == null) {
                PsiElement pub = factory.createPub();
                if (decl instanceof RsNamedFieldDecl) {
                    decl.addBefore(pub, ((RsNamedFieldDecl) decl).getIdentifier());
                } else if (decl instanceof RsTupleFieldDecl) {
                    decl.addBefore(pub, ((RsTupleFieldDecl) decl).getTypeReference());
                }
            }
        }

        String fieldsText = toBeReplaced.getText();
        String text;
        if (isTuple) {
            text = formattedVis + "struct " + name + typeParametersText + fieldsText + whereClause + ";";
        } else {
            text = formattedVis + "struct " + name + typeParametersText + whereClause + fieldsText;
        }
        String attributesText = attributes.stream().map(PsiElement::getText).collect(Collectors.joining("\n"));
        String textWithAttributes = attributesText + "\n" + text;
        RsStructItem struct = factory.createStruct(textWithAttributes);
        RsStructItem inserted = (RsStructItem) enumItem.getParent().addBefore(struct, enumItem);

        for (RsReferenceElement occurrence : occurrences) {
            if (occurrence.getReference() == null || occurrence.getReference().resolve() == null) {
                RsImportHelper.importElement(occurrence, inserted);
            }
        }

        RsPsiFactory.TupleField tupleField = new RsPsiFactory.TupleField(inserted.getDeclaredType(), false);
        RsTupleFields newFields = factory.createTupleFields(Collections.singletonList(tupleField));
        RsTupleFields replaced = (RsTupleFields) toBeReplaced.replace(newFields);
        RsPath pathInReplaced = PsiTreeUtil.findChildOfType(replaced, RsPath.class);
        if (pathInReplaced != null) {
            occurrences.add(pathInReplaced);
        }

        List<PsiElement> additionalElementsToRename = occurrences.stream()
            .filter(o -> o.getReference() == null || o.getReference().resolve() != inserted)
            .collect(Collectors.toList());

        // the struct is formatted before the caret is put on its name after the refactoring
        PsiDocumentManager.getInstance(project).doPostponedOperationsAndUnblockDocument(myEditor.getDocument());
        SmartPointerManager pointerManager = SmartPointerManager.getInstance(project);
        SmartPsiElementPointer<RsStructItem> insertedPointer = pointerManager.createSmartPsiElementPointer(inserted);
        List<SmartPsiElementPointer<PsiElement>> additionalPointers = additionalElementsToRename.stream()
            .map(pointerManager::createSmartPsiElementPointer)
            .collect(Collectors.toList());
        runAfterRefactoring(() -> {
            RsStructItem insertedStruct = insertedPointer.getElement();
            if (insertedStruct == null || myEditor.isDisposed()) {
                return;
            }
            List<PsiElement> additional = new ArrayList<>();
            for (SmartPsiElementPointer<PsiElement> pointer : additionalPointers) {
                PsiElement element = pointer.getElement();
                if (element != null) {
                    additional.add(element);
                }
            }
            offerStructRename(project, myEditor, insertedStruct, additional);
        });
    }

    private PsiElement replaceUsage(
        @Nonnull PsiElement element,
        @Nonnull String name,
        @Nonnull RsPsiFactory factory,
        boolean isTuple,
        @Nonnull PsiElement toBeReplaced
    ) {
        if (isTuple) {
            return replaceTupleUsage(element, name, factory, (RsTupleFields) toBeReplaced);
        } else {
            return replaceStructUsage(element, name, factory);
        }
    }

    private PsiElement replaceTupleUsage(
        @Nonnull PsiElement element,
        @Nonnull String name,
        @Nonnull RsPsiFactory factory,
        @Nonnull RsTupleFields fields
    ) {
        PsiElement pathExpr = element.getParent();
        if (pathExpr instanceof RsPathExpr) {
            PsiElement parent = pathExpr.getParent();
            if (parent instanceof RsCallExpr) {
                // constructor call
                RsCallExpr callExpr = (RsCallExpr) parent;
                String argumentsText = callExpr.getValueArgumentList().getText();
                argumentsText = argumentsText.substring(1, argumentsText.length() - 1);
                RsCallExpr call = factory.createFunctionCall(name, argumentsText);
                RsCallExpr binding = factory.createFunctionCall(callExpr.getExpr().getText(), Collections.singletonList(call));
                RsCallExpr replaced = (RsCallExpr) callExpr.replace(binding);
                RsExpr firstArg = replaced.getValueArgumentList().getExprList().isEmpty() ? null : replaced.getValueArgumentList().getExprList().get(0);
                if (firstArg == null) return null;
                return PsiTreeUtil.findChildOfType(firstArg, RsReferenceElement.class);
            } else {
                // constructor reference
                int argCount = fields.getTupleFieldDeclList().size();
                List<String> args = new ArrayList<>();
                for (int i = 0; i < argCount; i++) args.add("p" + i);
                String argumentsText = String.join(",", args);
                RsCallExpr call = factory.createFunctionCall(name, argumentsText);
                RsCallExpr binding = factory.createFunctionCall(((RsPathExpr) pathExpr).getPath().getText(), Collections.singletonList(call));
                RsLambdaExpr lambda = (RsLambdaExpr) factory.createExpression("|" + argumentsText + "| " + binding.getText());
                RsLambdaExpr replaced = (RsLambdaExpr) pathExpr.replace(lambda);
                RsCallExpr replacedCall = (RsCallExpr) replaced.getExpr();
                RsExpr firstArg = replacedCall.getValueArgumentList().getExprList().isEmpty() ? null : replacedCall.getValueArgumentList().getExprList().get(0);
                if (firstArg == null) return null;
                return PsiTreeUtil.findChildOfType(firstArg, RsReferenceElement.class);
            }
        } else {
            RsPatTupleStruct patTupleStruct = PsiTreeUtil.getParentOfType(element, RsPatTupleStruct.class);
            if (patTupleStruct == null) return null;
            RsPatTupleStruct innerPat = factory.createPatTupleStruct(name, patTupleStruct.getPatList());
            RsPatTupleStruct bindingPat = factory.createPatTupleStruct(patTupleStruct.getPath().getText(), Collections.singletonList(innerPat));
            RsPatTupleStruct replacedPat = (RsPatTupleStruct) patTupleStruct.replace(bindingPat);
            RsPat firstPat = replacedPat.getPatList().isEmpty() ? null : replacedPat.getPatList().get(0);
            if (firstPat == null) return null;
            return PsiTreeUtil.findChildOfType(firstPat, RsReferenceElement.class);
        }
    }

    private PsiElement replaceStructUsage(
        @Nonnull PsiElement element,
        @Nonnull String name,
        @Nonnull RsPsiFactory factory
    ) {
        PsiElement parent = PsiTreeUtil.getParentOfType(element, RsPatStruct.class, RsStructLiteral.class);
        if (parent instanceof RsPatStruct) {
            RsPatStruct patStruct = (RsPatStruct) parent;
            RsPath path = patStruct.getPath();
            RsPatStruct binding = factory.createPatStruct(name, patStruct.getPatFieldList(), patStruct.getPatRest());
            RsPatTupleStruct newPat = factory.createPatTupleStruct(path.getText(), Collections.singletonList(binding));
            RsPatTupleStruct replaced = (RsPatTupleStruct) patStruct.replace(newPat);
            RsPat firstPat = replaced.getPatList().isEmpty() ? null : replaced.getPatList().get(0);
            if (firstPat == null) return null;
            return PsiTreeUtil.findChildOfType(firstPat, RsReferenceElement.class);
        } else if (parent instanceof RsStructLiteral) {
            RsStructLiteral structLiteral = (RsStructLiteral) parent;
            RsStructLiteral literal = factory.createStructLiteral(name, structLiteral.getStructLiteralBody().getText());
            RsCallExpr binding = factory.createFunctionCall(structLiteral.getPath().getText(), Collections.singletonList(literal));
            RsCallExpr replaced = (RsCallExpr) structLiteral.replace(binding);
            RsExpr firstArg = replaced.getValueArgumentList().getExprList().isEmpty() ? null : replaced.getValueArgumentList().getExprList().get(0);
            if (firstArg == null) return null;
            return PsiTreeUtil.findChildOfType(firstArg, RsReferenceElement.class);
        }
        return null;
    }

    @Nonnull
    @Override
    protected consulo.localize.LocalizeValue getCommandName() {
        String name = myCtx.getName() != null ? myCtx.getName() : "";
        return consulo.localize.LocalizeValue.of(RsBundle.message("command.name.extracting.variant", name));
    }

    @Nonnull
    @Override
    protected UsageViewDescriptor createUsageViewDescriptor(@Nonnull UsageInfo[] usages) {
        return new BaseUsageViewDescriptor(myCtx);
    }

    @Nonnull
    @Override
    protected String getRefactoringId() {
        return "refactoring.extractEnumVariant";
    }

    @RequiredUIAccess
    private static void offerStructRename(
        @Nonnull Project project,
        @Nonnull Editor editor,
        @Nonnull RsStructItem inserted,
        @Nonnull List<PsiElement> additionalElementsToRename
    ) {
        PsiElement identifier = inserted.getIdentifier();
        if (identifier == null) return;
        consulo.document.util.TextRange range = identifier.getTextRange();
        if (range == null) return;
        editor.getCaretModel().moveToOffset(range.getStartOffset());
        new RsInPlaceVariableIntroducer(inserted, editor, project,
            RsBundle.message("command.name.choose.struct.name"), additionalElementsToRename)
            .performInplaceRefactoring(null);
    }
}
