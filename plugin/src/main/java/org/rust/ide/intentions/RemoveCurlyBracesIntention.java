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
import org.rust.ide.utils.PsiModificationUtil;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.*;
import org.rust.lang.core.psi.ext.impl.PsiElementExt;
import org.rust.lang.core.psi.ext.impl.RsPathUtil;
import org.rust.lang.core.psi.ext.impl.RsUseGroupUtil;
import org.rust.lang.core.psi.ext.impl.RsUseSpeckUtil;
import org.rust.lang.core.psi.impl.*;

import java.util.List;

public class RemoveCurlyBracesIntention extends RsElementBaseIntentionAction<RemoveCurlyBracesIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.RemoveCurlyBracesIntention";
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
        return RustLocalize.intentionRemoveCurlyBracesDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionRemoveCurlyBracesBefore(),
            RustLocalize.intentionRemoveCurlyBracesAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.remove.curly.braces"));
    }

    @Nonnull
    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    public static class Context {
        private final RsPath myPath;
        private final RsUseGroup myUseGroup;
        private final String myName;

        public Context(@Nonnull RsPath path, @Nonnull RsUseGroup useGroup, @Nonnull String name) {
            myPath = path;
            myUseGroup = useGroup;
            myName = name;
        }

        @Nonnull
        public RsPath getPath() {
            return myPath;
        }

        @Nonnull
        public RsUseGroup getUseGroup() {
            return myUseGroup;
        }

        @Nonnull
        public String getName() {
            return myName;
        }
    }

    @Nullable
    @Override
    public Context findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        PsiElement current = element;
        while (current != null) {
            if (current instanceof RsUseSpeck) {
                Context ctx = createContextIfCompatible((RsUseSpeck) current);
                if (ctx != null) return ctx;
            }
            current = current.getParent();
        }
        return null;
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        int caret = editor.getCaretModel().getOffset();
        int groupStart = PsiElementExt.getStartOffset(ctx.getUseGroup());
        int groupEnd = PsiElementExt.getEndOffset(ctx.getUseGroup());
        int newOffset;
        if (caret < groupStart) {
            newOffset = caret;
        } else if (caret < groupEnd) {
            newOffset = caret - 1;
        } else {
            newOffset = caret - 2;
        }

        removeCurlyBracesFromUseSpeck(ctx);
        editor.getCaretModel().moveToOffset(newOffset);
    }

    @Nullable
    public static Context createContextIfCompatible(@Nonnull RsUseSpeck useSpeck) {
        RsUseGroup useGroup = useSpeck.getUseGroup();
        if (useGroup == null) return null;
        RsPath path = useSpeck.getPath();
        if (path == null) return null;
        RsUseSpeck trivial = RsUseGroupUtil.getAsTrivial(useGroup);
        if (trivial == null) return null;
        String name = trivial.getText();
        if (!PsiModificationUtil.canReplace(useGroup)) return null;
        return new Context(path, useGroup, name);
    }

    public static void removeCurlyBracesFromUseSpeck(@Nonnull Context ctx) {
        RsPath path = ctx.getPath();
        RsUseGroup useGroup = ctx.getUseGroup();
        String name = ctx.getName();

        RsPsiFactory factory = new RsPsiFactory(useGroup.getProject());
        RsUseSpeck newUseSpeck = factory.createUseSpeck("dummy::" + name);
        RsPath newPath = newUseSpeck.getPath();
        if (newPath == null) return;
        RsPath newSubPath = RsPathUtil.basePath(newPath);

        newSubPath.replace(path.copy());
        path.replace(newPath);
        PsiElement coloncolon = RsUseSpeckUtil.getParentUseSpeck(useGroup).getColoncolon();
        if (coloncolon != null) coloncolon.delete();
        RsAlias alias = newUseSpeck.getAlias();
        if (alias != null) {
            useGroup.replace(alias.copy());
        } else {
            useGroup.delete();
        }
    }
}
