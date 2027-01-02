/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import org.rust.RsBundle;
import org.rust.ide.inspections.imports.AutoImportFixFactory;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.psi.RsMatchArm;
import org.rust.lang.core.psi.RsPatBinding;
import org.rust.lang.core.psi.RsPatIdent;
import org.rust.lang.core.psi.ext.impl.RsPsiJavaUtil;

import java.util.List;

public class AddImportForPatternIntention extends RsElementBaseIntentionAction<AddImportForPatternIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.AddImportForPatternIntention";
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
        return RustLocalize.intentionAddImportForPatternDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionAddImportForPatternBefore(),
            RustLocalize.intentionAddImportForPatternAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getText(@Nonnull Context ctx) {
        return LocalizeValue.of(RsBundle.message("intention.name.import"));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.family.name.add.import.for.path.in.pattern"));
    }

    @Override
    public boolean startInWriteAction() {
        return false;
    }

    @Override
    public PsiFile getElementToMakeWritable(PsiFile currentFile) {
        return currentFile;
    }

    public static class Context {
        public final RsPatIdent pat;
        /** An AutoImportFix.Context instance stored as Object because the class
         *  resides in a package named "import" (Java reserved keyword). */
        public final Object autoImportContext;

        public Context(RsPatIdent pat, Object autoImportContext) {
            this.pat = pat;
            this.autoImportContext = autoImportContext;
        }
    }

    @Override
    public Context findApplicableContext(Project project, Editor editor, PsiElement element) {
        RsPatBinding pat = RsPsiJavaUtil.ancestorOrSelf(element, RsPatBinding.class);
        if (pat == null) return null;
        if (pat.getBindingMode() != null) return null;
        PsiElement parent = pat.getParent();
        if (!(parent instanceof RsPatIdent)) return null;
        RsPatIdent patIdent = (RsPatIdent) parent;
        RsMatchArm matchArm = RsPsiJavaUtil.ancestorStrict(patIdent, RsMatchArm.class);
        if (matchArm == null) return null;
        if (!consulo.language.psi.util.PsiTreeUtil.isAncestor(matchArm.getPat(), patIdent, false)) return null;
        if (!pat.getReference().multiResolve().isEmpty()) return null;

        var context = AutoImportFixFactory.findApplicableContext(pat);
        if (context == null) return null;
        return new Context(patIdent, context);
    }

    @Override
    public void invoke(Project project, Editor editor, Context ctx) {
        AutoImportFixFactory.invoke(ctx.pat, ctx.autoImportContext, project, null);
    }
}
