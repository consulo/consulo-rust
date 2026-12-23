/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring;

import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.language.editor.refactoring.inline.InlineOptionsDialog;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.lang.core.psi.ext.RsNameIdentifierOwner;
import org.rust.lang.core.resolve.ref.RsReference;

public abstract class RsInlineDialog extends InlineOptionsDialog {
    @Nullable
    private final RsReference myRefElement;

    protected RsInlineDialog(
        @Nonnull RsNameIdentifierOwner element,
        @Nullable RsReference refElement,
        @Nonnull Project project
    ) {
        super(project, element, LocalizeValue.empty());
        myRefElement = refElement;
        myInvokedOnReference = refElement != null;
        setPreviewResults(true);
    }

    @Nonnull
    @Override
    public LocalizeValue getTitle() {
        return getBorderTitle();
    }

    @Nonnull
    protected String getOccurrencesText(int occurrences) {
        if (occurrences < 0) {
            return "";
        } else if (occurrences == 1) {
            return "has 1 occurrence";
        } else {
            return "has " + occurrences + " occurrences";
        }
    }

    @Override
    public boolean isInlineThis() {
        return false;
    }
}
