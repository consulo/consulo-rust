/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiElement;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.RsBundle;
import org.rust.ide.refactoring.inlineTypeAlias.RsInlineTypeAliasProcessor;
import org.rust.ide.utils.PsiModificationUtil;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.imports.RsImportHelper;
import org.rust.lang.core.psi.RsPath;
import org.rust.lang.core.psi.RsTypeAlias;
import org.rust.lang.core.psi.RsTypeReference;
import org.rust.lang.core.psi.ext.RsElement;
import org.rust.lang.core.resolve.ref.RsPathReferenceImpl;
import org.rust.lang.core.types.BoundElement;
import org.rust.lang.core.types.RsTypesUtil;
import org.rust.lang.core.types.Substitution;

import java.util.List;

/** See also {@link RsInlineTypeAliasProcessor} */
public class SubstituteTypeAliasIntention extends RsElementBaseIntentionAction<SubstituteTypeAliasIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.SubstituteTypeAliasIntention";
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
        return RustLocalize.intentionSubstituteTypeAliasDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionSubstituteTypeAliasBefore(),
            RustLocalize.intentionSubstituteTypeAliasAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.substitute.type.alias"));
    }

    public static class Context {
        private final RsPath myPath;
        private final RsTypeAlias myTypeAlias;
        private final RsTypeReference myTypeAliasReference;
        private final Substitution mySubstitution;

        public Context(@Nonnull RsPath path, @Nonnull RsTypeAlias typeAlias,
                       @Nonnull RsTypeReference typeAliasReference, @Nonnull Substitution substitution) {
            myPath = path;
            myTypeAlias = typeAlias;
            myTypeAliasReference = typeAliasReference;
            mySubstitution = substitution;
        }

        @Nonnull
        public RsPath getPath() {
            return myPath;
        }

        @Nonnull
        public RsTypeAlias getTypeAlias() {
            return myTypeAlias;
        }

        @Nonnull
        public RsTypeReference getTypeAliasReference() {
            return myTypeAliasReference;
        }

        @Nonnull
        public Substitution getSubstitution() {
            return mySubstitution;
        }
    }

    @Nullable
    @Override
    public Context findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        RsPath path = PsiTreeUtil.getParentOfType(element, RsPath.class);
        if (path == null) return null;
        if (path.getReference() == null) return null;
        BoundElement<?> target = RsPathReferenceImpl.advancedResolveTypeAliasToImpl(path.getReference());
        if (target == null) return null;
        PsiElement resolved = target.getTypedElement();
        if (!(resolved instanceof RsTypeAlias)) return null;
        RsTypeAlias typeAlias = (RsTypeAlias) resolved;
        RsTypeReference typeRef = typeAlias.getTypeReference();
        if (typeRef == null) return null;

        if (!PsiModificationUtil.canReplace(path)) return null;

        return new Context(path, typeAlias, typeRef, target.getSubst());
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        Substitution substitution = RsInlineTypeAliasProcessor.tryGetTypeAliasSubstitutionUsingParent(ctx.getPath(), ctx.getTypeAlias());
        if (substitution == null) {
            substitution = ctx.getSubstitution();
        }
        org.rust.lang.core.psi.ext.RsElement inlined = RsInlineTypeAliasProcessor.fillPathWithActualType(ctx.getPath(), ctx.getTypeAliasReference(), substitution);
        if (inlined == null) return;
        RsImportHelper.importTypeReferencesFromTy(inlined, RsTypesUtil.getRawType(ctx.getTypeAliasReference()));
    }
}
