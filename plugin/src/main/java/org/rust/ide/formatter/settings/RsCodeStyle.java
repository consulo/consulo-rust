/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.formatter.settings;

import consulo.language.codeStyle.localize.CodeStyleLocalize;
import consulo.language.codeStyle.property.CodeStyleProperty;
import consulo.language.codeStyle.property.CodeStylePropertyGroup;
import consulo.rust.localize.RustLocalize;

/**
 * The options only Rust has.
 */
public final class RsCodeStyle {
    // the name of the element in the xml of older versions
    public static final CodeStylePropertyGroup GROUP = CodeStylePropertyGroup.create("RsCodeStyleSettings");

    private static final int MAX_BLANK_LINES = 10;

    public static final CodeStyleProperty<Boolean> SPACE_AROUND_ASSOC_TYPE_BINDING = GROUP.bool("SPACE_AROUND_ASSOC_TYPE_BINDING")
        .title(RustLocalize.settingsRustCodeStyleAroundAssociatedTypeBindings())
        .section(CodeStyleLocalize.groupSpacesInTypeParametersBlock())
        .build();

    public static final CodeStyleProperty<Boolean> ALLOW_ONE_LINE_MATCH = GROUP.bool("ALLOW_ONE_LINE_MATCH")
        .title(RustLocalize.settingsRustCodeStyleMatchExpressionsInOneLine())
        .section(CodeStyleLocalize.wrappingKeepWhenReformatting())
        .build();

    public static final CodeStyleProperty<Boolean> PRESERVE_PUNCTUATION = GROUP.bool("PRESERVE_PUNCTUATION")
        .title(RustLocalize.settingsRustCodeStylePunctuation())
        .section(CodeStyleLocalize.wrappingKeepWhenReformatting())
        .build();

    public static final CodeStyleProperty<Boolean> ALIGN_RET_TYPE = GROUP.bool("ALIGN_RET_TYPE")
        .title(RustLocalize.settingsRustCodeStyleAlignReturnType())
        .section(CodeStyleLocalize.wrappingMethodParameters())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> ALIGN_WHERE_CLAUSE = GROUP.bool("ALIGN_WHERE_CLAUSE")
        .title(RustLocalize.settingsRustCodeStyleAlignWhereClause())
        .section(CodeStyleLocalize.wrappingMethodParameters())
        .build();

    public static final CodeStyleProperty<Boolean> ALIGN_TYPE_PARAMS = GROUP.bool("ALIGN_TYPE_PARAMS")
        .title(CodeStyleLocalize.wrappingAlignWhenMultiline())
        .section(CodeStyleLocalize.groupSpacesInTypeParametersBlock())
        .build();

    public static final CodeStyleProperty<Boolean> INDENT_WHERE_CLAUSE = GROUP.bool("INDENT_WHERE_CLAUSE")
        .title(RustLocalize.settingsRustCodeStyleIndentWhereClause())
        .section(CodeStyleLocalize.groupSpacesInTypeParametersBlock())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Boolean> ALIGN_WHERE_BOUNDS = GROUP.bool("ALIGN_WHERE_BOUNDS")
        .title(RustLocalize.settingsRustCodeStyleAlignWhereClauseBounds())
        .section(CodeStyleLocalize.groupSpacesInTypeParametersBlock())
        .defaultValue(true)
        .build();

    public static final CodeStyleProperty<Integer> MIN_NUMBER_OF_BLANKS_BETWEEN_ITEMS =
        GROUP.integer("MIN_NUMBER_OF_BLANKS_BETWEEN_ITEMS", 0, MAX_BLANK_LINES)
            .title(RustLocalize.settingsRustCodeStyleBetweenDeclarations())
            .section(CodeStyleLocalize.titleMinimumBlankLines())
            .defaultValue(1)
            .build();

    private RsCodeStyle() {
    }
}
