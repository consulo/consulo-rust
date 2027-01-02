/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.language.editor.intention.IntentionContext;
import consulo.language.psi.PsiElement;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;

import java.util.function.Function;

/**
 * The elements which an intention is asked for: the one to the right of the caret, then the one to the left.
 */
final class CaretElements {
    private CaretElements() {
    }

    /**
     * @return the first result which is not null
     */
    @Nullable
    static <T> T find(@Nonnull IntentionContext context, @Nonnull Function<PsiElement, T> function) {
        PsiElement right = context.findLeaf();
        if (right == null) {
            return null;
        }
        T result = function.apply(right);
        if (result != null) {
            return result;
        }
        PsiElement left = context.file().findElementAt(context.offset() - 1);
        return left == null || left == right ? null : function.apply(left);
    }
}
