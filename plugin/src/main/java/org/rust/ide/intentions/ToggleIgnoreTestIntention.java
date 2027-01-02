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
import org.rust.lang.core.psi.RsFunction;
import org.rust.lang.core.psi.RsOuterAttr;
import org.rust.lang.core.psi.ext.impl.RsAttrOwnerExtUtil;
import org.rust.lang.core.psi.ext.impl.RsDocAndAttributeOwnerUtil;
import org.rust.lang.core.psi.ext.impl.RsFunctionUtil;
import org.rust.lang.core.psi.ext.impl.RsOuterAttributeOwnerUtil;
import org.rust.lang.core.psi.impl.RsPsiFactory;

import java.util.List;

public class ToggleIgnoreTestIntention extends RsElementBaseIntentionAction<ToggleIgnoreTestIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.ToggleIgnoreTestIntention";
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
        return RustLocalize.intentionToggleIgnoreTestDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionToggleIgnoreTestBefore(),
            RustLocalize.intentionToggleIgnoreTestAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.toggle.ignore.for.tests"));
    }

    @Nonnull
    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    public static class Context {
        private final RsFunction myElement;

        public Context(@Nonnull RsFunction element) {
            myElement = element;
        }

        @Nonnull
        public RsFunction getElement() {
            return myElement;
        }
    }

    @Nullable
    @Override
    public Context findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        PsiElement parent = element.getParent();
        if (!(parent instanceof RsFunction)) return null;
        RsFunction function = (RsFunction) parent;
        if (!RsFunctionUtil.isTest(function)) return null;
        return new Context(function);
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        RsOuterAttr existingIgnore = RsDocAndAttributeOwnerUtil.findOuterAttr(ctx.getElement(), "ignore");
        if (existingIgnore == null) {
            RsOuterAttr ignore = new RsPsiFactory(project).createOuterAttr("ignore");
            RsOuterAttr test = RsDocAndAttributeOwnerUtil.findOuterAttr(ctx.getElement(), "test");
            ctx.getElement().addBefore(ignore, test);
        } else {
            existingIgnore.delete();
        }
    }
}
