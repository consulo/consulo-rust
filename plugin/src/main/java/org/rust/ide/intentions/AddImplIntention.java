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
import org.rust.RsBundle;
import org.rust.ide.utils.PsiInsertionPlace;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.ext.RsStructOrEnumItemElement;
import org.rust.lang.core.psi.ext.impl.RsPsiJavaUtil;
import org.rust.lang.core.psi.impl.RsPsiFactory;

import java.util.List;

public class AddImplIntention extends RsElementBaseIntentionAction<AddImplIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.AddImplIntention";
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
        return RustLocalize.intentionAddImplDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionAddImplBefore(),
            RustLocalize.intentionAddImplAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.add.impl.block"));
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
        PsiElement newImpl = new RsPsiFactory(project).createInherentImplItem(ctx.typeName, ctx.type.getTypeParameterList(), ctx.type.getWhereClause());
        PsiElement insertedImpl = ctx.placeForImpl.insert(newImpl);
        org.rust.openapiext.ui.Editor.moveCaretToOffset(editor, insertedImpl, insertedImpl.getTextRange().getEndOffset() - 1);
    }
}
