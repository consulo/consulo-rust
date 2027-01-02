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
import org.rust.ide.fixes.AddRemainingArmsFix;
import org.rust.ide.fixes.AddWildcardArmFix;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.match.Pattern;
import org.rust.lang.core.psi.RsMatchExpr;
import org.rust.lang.core.psi.ext.impl.RsPsiJavaUtil;

import java.util.List;

public class AddWildcardArmIntention extends AddRemainingArmsIntention {
    @Override
    @Nonnull
    public String getId() {
        return "rust.AddWildcardArmIntention";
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
        return RustLocalize.intentionAddWildcardArmDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionAddWildcardArmBefore(),
            RustLocalize.intentionAddWildcardArmAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(AddWildcardArmFix.NAME);
    }

    @Override
    public Context findApplicableContext(Project project, Editor editor, PsiElement element) {
        Context ctx = super.findApplicableContext(project, editor, element);
        if (ctx == null) return null;
        if (RsPsiJavaUtil.getArms(ctx.matchExpr).isEmpty()) return null;
        return ctx;
    }

    @Override
    protected AddRemainingArmsFix createQuickFix(RsMatchExpr matchExpr, List<Pattern> patterns) {
        return new AddWildcardArmFix(matchExpr);
    }
}
