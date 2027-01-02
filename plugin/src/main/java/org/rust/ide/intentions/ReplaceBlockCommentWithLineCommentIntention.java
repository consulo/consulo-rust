/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.ast.IElementType;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.psi.PsiComment;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiWhiteSpace;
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
import org.rust.lang.core.psi.RsTokenType;
import org.rust.lang.core.psi.ext.impl.PsiElementExt;
import org.rust.lang.core.psi.impl.RsPsiFactory;

import java.util.List;

public class ReplaceBlockCommentWithLineCommentIntention extends RsElementBaseIntentionAction<PsiComment> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.ReplaceBlockCommentWithLineCommentIntention";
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
        return RustLocalize.intentionReplaceBlockCommentWithLineCommentDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionReplaceBlockCommentWithLineCommentBefore(),
            RustLocalize.intentionReplaceBlockCommentWithLineCommentAfter()
        ));
    }

    private static final int BLOCK_COMMENT_DELIMITER_LEN = 2; // the length of /* or */

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.family.name.replace.with.end.line.comment"));
    }

    @Nonnull
    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    @Nonnull
    @Override
    public InvokeInside getFunctionLikeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    @Nullable
    @Override
    public PsiComment findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        PsiComment comment = PsiElementExt.ancestorOrSelf(element, PsiComment.class);
        if (comment == null) return null;
        if (((IElementType) comment.getTokenType()) != RsTokenType.BLOCK_COMMENT) return null;
        if (!PsiModificationUtil.canReplace(comment)) return null;
        return comment;
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiComment ctx) {
        PsiComment blockComment = ctx;
        RsPsiFactory factory = new RsPsiFactory(project);

        String space = "";
        PsiElement prevSibling = blockComment.getPrevSibling();
        if (prevSibling instanceof PsiWhiteSpace) {
            String wsText = prevSibling.getText();
            int lastNewline = wsText.lastIndexOf('\n');
            if (lastNewline >= 0) {
                space = wsText.substring(lastNewline + 1);
            }
        }

        PsiElement indent = factory.createWhitespace("\n" + space);

        String content = getContent(blockComment);
        String[] lines = content.split("\n", -1);

        int lastIndex = lines.length - 1;
        PsiElement parent = blockComment.getParent();
        for (int i = lines.length - 1; i >= 0; i--) {
            String commentText = lines[i].trim();
            PsiElement newLineComment = factory.createLineComment(" " + commentText);
            parent.addAfter(newLineComment, blockComment);

            if (i != lastIndex) {
                parent.addAfter(indent, blockComment);
            }
        }

        blockComment.delete();
    }

    @Nonnull
    private String getContent(@Nonnull PsiComment comment) {
        String text = comment.getText();
        String stripped = text.substring(BLOCK_COMMENT_DELIMITER_LEN, text.length() - BLOCK_COMMENT_DELIMITER_LEN);
        return stripped.trim();
    }
}
