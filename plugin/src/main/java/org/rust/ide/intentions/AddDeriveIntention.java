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
import org.rust.ide.intentions.util.macros.InvokeInside;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.RsOuterAttr;
import org.rust.lang.core.psi.ext.RsStructOrEnumItemElement;
import org.rust.lang.core.psi.ext.impl.RsPsiJavaUtil;
import org.rust.lang.core.psi.impl.RsPsiFactory;

import java.util.List;

public class AddDeriveIntention extends RsElementBaseIntentionAction<AddDeriveIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.AddDeriveIntention";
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
        return RustLocalize.intentionAddDeriveDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionAddDeriveBefore(),
            RustLocalize.intentionAddDeriveAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.add.derive.clause"));
    }

    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    public static class Context {
        public final RsStructOrEnumItemElement item;
        public final PsiElement itemStart;

        public Context(RsStructOrEnumItemElement item, PsiElement itemStart) {
            this.item = item;
            this.itemStart = itemStart;
        }
    }

    @Override
    public Context findApplicableContext(Project project, Editor editor, PsiElement element) {
        RsStructOrEnumItemElement item = RsPsiJavaUtil.ancestorStrict(element, RsStructOrEnumItemElement.class);
        if (item == null) return null;
        PsiElement keyword = RsPsiJavaUtil.firstKeyword(item);
        if (keyword == null) return null;
        return new Context(item, keyword);
    }

    @Override
    public void invoke(Project project, Editor editor, Context ctx) {
        RsOuterAttr deriveAttr = findOrCreateDeriveAttr(project, ctx.item, ctx.itemStart);
        moveCaret(editor, deriveAttr);
    }

    private RsOuterAttr findOrCreateDeriveAttr(Project project, RsStructOrEnumItemElement item, PsiElement keyword) {
        RsOuterAttr existingDeriveAttr = RsPsiJavaUtil.findOuterAttr(item, "derive");
        if (existingDeriveAttr != null) {
            return existingDeriveAttr;
        }

        RsOuterAttr attr = new RsPsiFactory(project).createOuterAttr("derive()");
        return (RsOuterAttr) item.addBefore(attr, keyword);
    }

    private void moveCaret(Editor editor, RsOuterAttr deriveAttr) {
        int offset;
        if (deriveAttr.getMetaItem().getMetaItemArgs() != null && deriveAttr.getMetaItem().getMetaItemArgs().getRparen() != null) {
            offset = deriveAttr.getMetaItem().getMetaItemArgs().getRparen().getTextOffset();
        } else {
            offset = deriveAttr.getRbrack().getTextOffset();
        }
        org.rust.openapiext.ui.Editor.moveCaretToOffset(editor, deriveAttr, offset);
    }
}
