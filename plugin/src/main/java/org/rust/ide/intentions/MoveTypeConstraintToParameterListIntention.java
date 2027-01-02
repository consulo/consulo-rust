/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.RsBundle;
import org.rust.ide.intentions.util.macros.InvokeInside;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.*;
import org.rust.lang.core.psi.ext.impl.*;
import org.rust.lang.core.psi.ext.impl.RsLifetimeParameterUtil;
import org.rust.lang.core.psi.ext.impl.RsTypeParameterListUtil;
import org.rust.lang.core.psi.ext.impl.RsTypeParameterUtil;
import org.rust.lang.core.psi.ext.impl.RsTypeReferenceUtil;
import org.rust.lang.core.psi.impl.*;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class MoveTypeConstraintToParameterListIntention extends RsElementBaseIntentionAction<RsWhereClause> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.MoveTypeConstraintToParameterListIntention";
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
        return RustLocalize.intentionMoveTypeConstraintToParameterListDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionMoveTypeConstraintToParameterListBefore(),
            RustLocalize.intentionMoveTypeConstraintToParameterListAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.move.type.constraint.to.parameter.list"));
    }

    @Nonnull
    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    @Nullable
    @Override
    public RsWhereClause findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        RsWhereClause whereClause = PsiElementExt.ancestorStrict(element, RsWhereClause.class);
        if (whereClause == null) return null;
        List<RsWherePred> wherePredList = whereClause.getWherePredList();
        if (wherePredList.isEmpty()) return null;

        RsGenericDeclaration declaration = PsiElementExt.ancestorStrict(whereClause, RsGenericDeclaration.class);
        if (declaration == null) return null;
        RsTypeParameterList typeParameterList = declaration.getTypeParameterList();
        if (typeParameterList == null) return null;
        List<RsLifetimeParameter> lifetimes = typeParameterList.getLifetimeParameterList();
        List<RsTypeParameter> types = typeParameterList.getTypeParameterList();

        for (RsWherePred pred : wherePredList) {
            boolean lifetimeMatch = pred.getLifetime() != null &&
                pred.getLifetime().getReference() != null &&
                lifetimes.contains(pred.getLifetime().getReference().resolve());
            RsTypeReference typeRef = pred.getTypeReference();
            RsTypeReference skipped = typeRef != null ? RsTypeReferenceUtil.skipParens(typeRef) : null;
            boolean typeMatch = false;
            if (skipped instanceof RsPathType) {
                RsPath path = ((RsPathType) skipped).getPath();
                if (path != null && path.getReference() != null) {
                    typeMatch = types.contains(path.getReference().resolve());
                }
            }
            if (!lifetimeMatch && !typeMatch) return null;
        }
        return whereClause;
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull RsWhereClause ctx) {
        RsGenericDeclaration declaration = PsiElementExt.ancestorStrict(ctx, RsGenericDeclaration.class);
        if (declaration == null) return;

        RsTypeParameterList typeParameterList = declaration.getTypeParameterList();
        if (typeParameterList == null) return;

        List<RsGenericParameter> genericParameters = RsTypeParameterListUtil.getGenericParameters(typeParameterList);
        List<String> generics = new ArrayList<>();
        for (RsGenericParameter param : genericParameters) {
            if (param.getName() == null) continue;
            if (param instanceof RsTypeParameter) {
                generics.add(typeParameterText((RsTypeParameter) param));
            } else if (param instanceof RsLifetimeParameter) {
                generics.add(lifetimeParameterText((RsLifetimeParameter) param));
            } else if (param instanceof RsConstParameter) {
                generics.add(constParameterText((RsConstParameter) param));
            }
        }

        PsiElement newElement = new RsPsiFactory(project).createTypeParameterList(generics);
        PsiElement insertedParameterList = typeParameterList.replace(newElement);
        ctx.delete();
        org.rust.openapiext.ui.Editor.moveCaretToOffset(editor, insertedParameterList, PsiElementExt.getEndOffset(insertedParameterList));
    }

    @Nonnull
    private String typeParameterText(@Nonnull RsTypeParameter param) {
        StringBuilder sb = new StringBuilder();
        sb.append(param.getName());
        List<RsPolybound> bounds = RsTypeParameterUtil.getBounds(param);
        Set<String> seen = new LinkedHashSet<>();
        for (RsPolybound bound : bounds) {
            seen.add(bound.getText());
        }
        List<String> distinctBounds = new ArrayList<>(seen);
        if (!distinctBounds.isEmpty()) {
            sb.append(":");
            for (int i = 0; i < distinctBounds.size(); i++) {
                if (i > 0) sb.append("+");
                sb.append(distinctBounds.get(i));
            }
        }
        RsTypeReference typeRef = param.getTypeReference();
        if (typeRef != null) {
            sb.append("=").append(typeRef.getText());
        }
        return sb.toString();
    }

    @Nonnull
    private String lifetimeParameterText(@Nonnull RsLifetimeParameter param) {
        StringBuilder sb = new StringBuilder();
        sb.append(param.getName());
        List<RsLifetime> bounds = RsLifetimeParameterUtil.getBounds(param);
        Set<String> seen = new LinkedHashSet<>();
        for (RsLifetime bound : bounds) {
            seen.add(bound.getText());
        }
        List<String> distinctBounds = new ArrayList<>(seen);
        if (!distinctBounds.isEmpty()) {
            sb.append(":");
            for (int i = 0; i < distinctBounds.size(); i++) {
                if (i > 0) sb.append("+");
                sb.append(distinctBounds.get(i));
            }
        }
        return sb.toString();
    }

    @Nonnull
    private String constParameterText(@Nonnull RsConstParameter param) {
        StringBuilder sb = new StringBuilder();
        sb.append("const ");
        sb.append(param.getName());
        RsTypeReference typeRef = param.getTypeReference();
        if (typeRef != null) {
            sb.append(": ").append(typeRef.getText());
        }
        return sb.toString();
    }
}
