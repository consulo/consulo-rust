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
import org.toml.lang.psi.*;

import java.util.List;

public class SimplifyDependencySpecificationIntention extends RsTomlElementBaseIntentionAction<SimplifyDependencySpecificationIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.SimplifyDependencySpecificationIntention";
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
        return RustLocalize.intentionSimplifyDependencySpecificationDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionSimplifyDependencySpecificationBefore(),
            RustLocalize.intentionSimplifyDependencySpecificationAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.name.simplify.dependency.specification"));
    }

    @Nullable
    @Override
    protected Context findApplicableContextInternal(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        if (!Util.isCargoToml(element.getContainingFile())) return null;

        TomlKeyValue dependency = null;
        PsiElement current = element;
        while (current != null) {
            if (current instanceof TomlKeyValue) {
                TomlKeyValue kv = (TomlKeyValue) current;
                if (kv.getParent() instanceof TomlTable) {
                    TomlTable table = (TomlTable) kv.getParent();
                    if (Util.isDependencyListHeader(table.getHeader())) {
                        dependency = kv;
                        break;
                    }
                }
            }
            current = current.getParent();
        }
        if (dependency == null) return null;

        PsiElement depValue = dependency.getValue();
        if (!(depValue instanceof TomlInlineTable)) return null;
        TomlInlineTable dependencyValue = (TomlInlineTable) depValue;
        List<TomlKeyValue> entries = dependencyValue.getEntries();
        if (entries.size() != 1) return null;
        TomlKeyValue singleEntry = entries.get(0);
        List<TomlKeySegment> segments = singleEntry.getKey().getSegments();
        if (segments.size() != 1) return null;
        if (!"version".equals(segments.get(0).getText())) return null;
        TomlValue version = singleEntry.getValue();
        if (version == null) return null;

        return new Context(dependencyValue, version);
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        PsiElement replaced = ctx.myValue.replace(ctx.myVersion.copy());
        if (replaced != null) {
            editor.getCaretModel().moveToOffset(replaced.getTextRange().getEndOffset());
        }
    }

    public static class Context {
        private final TomlInlineTable myValue;
        private final TomlValue myVersion;

        public Context(@Nonnull TomlInlineTable value, @Nonnull TomlValue version) {
            myValue = value;
            myVersion = version;
        }
    }
}
