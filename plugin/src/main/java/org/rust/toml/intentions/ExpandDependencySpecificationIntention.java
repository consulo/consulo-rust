/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.toml.intentions;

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
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.toml.Util;
import org.toml.lang.psi.TomlKeyValue;
import org.toml.lang.psi.TomlLiteral;
import org.toml.lang.psi.TomlPsiFactory;
import org.toml.lang.psi.TomlTable;
import org.toml.lang.psi.ext.TomlLiteralExt;
import org.toml.lang.psi.ext.TomlLiteralKind;

import java.util.List;

public class ExpandDependencySpecificationIntention extends RsTomlElementBaseIntentionAction<TomlKeyValue> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.ExpandDependencySpecificationIntention";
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
        return RustLocalize.intentionExpandDependencySpecificationDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionExpandDependencySpecificationBefore(),
            RustLocalize.intentionExpandDependencySpecificationAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.expand.dependency.specification"));
    }

    @Nullable
    @Override
    protected TomlKeyValue findApplicableContextInternal(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        if (!Util.isCargoToml(element.getContainingFile())) return null;

        TomlKeyValue keyValue = PsiTreeUtil.getParentOfType(element, TomlKeyValue.class);
        if (keyValue == null) return null;
        if (!(keyValue.getParent() instanceof TomlTable)) return null;
        TomlTable table = (TomlTable) keyValue.getParent();
        if (!Util.isDependencyListHeader(table.getHeader())) return null;

        PsiElement value = keyValue.getValue();
        if (!(value instanceof TomlLiteral)) return null;
        Object kind = TomlLiteralExt.getKind((TomlLiteral) value);
        if (!(kind instanceof TomlLiteralKind.StringKind)) return null;

        return keyValue;
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull TomlKeyValue ctx) {
        String crateName = ctx.getKey().getText();
        PsiElement value = ctx.getValue();
        String crateVersion = value != null ? value.getText() : "\"\"";
        TomlPsiFactory factory = new TomlPsiFactory(project, false);
        TomlKeyValue newKeyValue = factory.createKeyValue(crateName + " = { version = " + crateVersion + " }");
        PsiElement replaced = ctx.replace(newKeyValue);
        editor.getCaretModel().moveToOffset(replaced.getTextRange().getEndOffset());
    }
}
