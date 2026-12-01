/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.lang;

import consulo.language.Language;
import consulo.localize.LocalizeValue;
import jakarta.annotation.Nonnull;

public final class RsLanguage extends Language {
    public static final String ID = "Rust";

    public static final RsLanguage INSTANCE = new RsLanguage();

    private RsLanguage() {
        super(ID, "text/rust", "text/x-rust", "application/x-rust");
    }

    @Override
    public boolean isCaseSensitive() {
        return true;
    }

    @Nonnull
    @Override
    public LocalizeValue getDisplayName() {
        return LocalizeValue.of("Rust");
    }
}
