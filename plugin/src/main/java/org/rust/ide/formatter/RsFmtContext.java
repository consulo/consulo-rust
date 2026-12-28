/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.formatter;

import consulo.language.codeStyle.Alignment;
import consulo.language.codeStyle.SpacingBuilder;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.CommonCodeStyleSettings;
import consulo.language.codeStyle.property.CodeStyleValues;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.ide.formatter.impl.RsSpacingUtil;
import org.rust.lang.RsLanguage;

import java.util.Objects;

public final class RsFmtContext {
    private final CommonCodeStyleSettings myCommonSettings;
    private final CodeStyleValues myValues;
    private final SpacingBuilder mySpacingBuilder;

    /**
     * Stores shared alignment object, e.g. for function declarations's parameters, return type and where clause.
     */
    private final Alignment mySharedAlignment;

    /**
     * Determine whether we have spotted opening delimiter during
     * construction of a <em>flat block</em>'s sub blocks list.
     *
     * We only care about opening delimiters ({@code (}, {@code [}, <code>{</code>, {@code <}, {@code |}) here,
     * because none of flat blocks has any children after block part (apart
     * from closing delimiter, which we have to handle separately anyways).
     */
    private final boolean myMetLBrace;

    public RsFmtContext(@Nonnull CommonCodeStyleSettings commonSettings,
                        @Nonnull CodeStyleValues values,
                        @Nonnull SpacingBuilder spacingBuilder,
                        @Nullable Alignment sharedAlignment,
                        boolean metLBrace) {
        myCommonSettings = commonSettings;
        myValues = values;
        mySpacingBuilder = spacingBuilder;
        mySharedAlignment = sharedAlignment;
        myMetLBrace = metLBrace;
    }

    public RsFmtContext(@Nonnull CommonCodeStyleSettings commonSettings,
                        @Nonnull CodeStyleValues values,
                        @Nonnull SpacingBuilder spacingBuilder) {
        this(commonSettings, values, spacingBuilder, null, false);
    }

    @Nonnull
    public CommonCodeStyleSettings getCommonSettings() {
        return myCommonSettings;
    }

    @Nonnull
    public CodeStyleValues getValues() {
        return myValues;
    }

    @Nonnull
    public SpacingBuilder getSpacingBuilder() {
        return mySpacingBuilder;
    }

    @Nullable
    public Alignment getSharedAlignment() {
        return mySharedAlignment;
    }

    public boolean getMetLBrace() {
        return myMetLBrace;
    }

    @Nonnull
    public RsFmtContext copy(@Nullable Alignment sharedAlignment, boolean metLBrace) {
        return new RsFmtContext(myCommonSettings, myValues, mySpacingBuilder, sharedAlignment, metLBrace);
    }

    @Nonnull
    public static RsFmtContext create(@Nonnull CodeStyleSettings settings) {
        CommonCodeStyleSettings commonSettings = settings.getCommonSettings(RsLanguage.INSTANCE);
        CodeStyleValues values = settings.getValues(RsLanguage.INSTANCE);
        return new RsFmtContext(commonSettings, values, RsSpacingUtil.createSpacingBuilder(commonSettings, values));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RsFmtContext that = (RsFmtContext) o;
        return myMetLBrace == that.myMetLBrace
            && Objects.equals(myCommonSettings, that.myCommonSettings)
            && Objects.equals(myValues, that.myValues)
            && Objects.equals(mySpacingBuilder, that.mySpacingBuilder)
            && Objects.equals(mySharedAlignment, that.mySharedAlignment);
    }

    @Override
    public int hashCode() {
        return Objects.hash(myCommonSettings, myValues, mySpacingBuilder, mySharedAlignment, myMetLBrace);
    }

    @Override
    public String toString() {
        return "RsFmtContext(" +
            "commonSettings=" + myCommonSettings +
            ", values=" + myValues +
            ", spacingBuilder=" + mySpacingBuilder +
            ", sharedAlignment=" + mySharedAlignment +
            ", metLBrace=" + myMetLBrace +
            ')';
    }
}
