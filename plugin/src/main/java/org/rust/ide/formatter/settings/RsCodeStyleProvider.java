/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.formatter.settings;

import consulo.annotation.component.ExtensionImpl;
import consulo.language.Language;
import consulo.language.codeStyle.CodeStyleDefaults;
import consulo.language.codeStyle.property.CodeStyleDescription;
import consulo.language.codeStyle.property.LanguageCodeStyleProvider;
import consulo.language.codeStyle.property.StandardCodeStyle;
import consulo.language.codeStyle.property.StandardCodeStylePages;
import consulo.language.codeStyle.property.StandardIndents;
import consulo.rust.localize.RustLocalize;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;

@ExtensionImpl
public class RsCodeStyleProvider implements LanguageCodeStyleProvider {
    @Override
    public Language getLanguage() {
        return RsLanguage.INSTANCE;
    }

    @Override
    public void describe(CodeStyleDescription description) {
        description.group(RsCodeStyle.GROUP);
        description.defaults()
            // continuation lines are indented by exactly one indent step
            .set(StandardCodeStyle.CONTINUATION_INDENT_SIZE, CodeStyleDefaults.DEFAULT_INDENT_SIZE)
            .set(StandardCodeStyle.RIGHT_MARGIN, 100)
            .set(StandardCodeStyle.ALIGN_MULTILINE_PARAMETERS_IN_CALLS, true)
            // comments as rustfmt leaves them
            .set(StandardCodeStyle.LINE_COMMENT_AT_FIRST_COLUMN, false)
            .set(StandardCodeStyle.LINE_COMMENT_ADD_SPACE, true)
            .set(StandardCodeStyle.BLOCK_COMMENT_AT_FIRST_COLUMN, false);

        description.indents(StandardIndents.SMART);
        description.page(StandardCodeStylePages.INDENTS).sample(RustLocalize.codestyleIndents(), RsFileType.INSTANCE);

        description.page(StandardCodeStylePages.SPACES)
            .sample(RustLocalize.codestyleSpaces(), RsFileType.INSTANCE)
            .add(RsCodeStyle.SPACE_AROUND_ASSOC_TYPE_BINDING);

        description.page(StandardCodeStylePages.WRAPPING)
            .sample(RustLocalize.codestyleWrapping(), RsFileType.INSTANCE)
            .add(
                StandardCodeStyle.RIGHT_MARGIN,
                StandardCodeStyle.KEEP_LINE_BREAKS,
                RsCodeStyle.ALLOW_ONE_LINE_MATCH,
                RsCodeStyle.PRESERVE_PUNCTUATION,
                StandardCodeStyle.ALIGN_MULTILINE_PARAMETERS,
                RsCodeStyle.ALIGN_RET_TYPE,
                RsCodeStyle.ALIGN_WHERE_CLAUSE,
                StandardCodeStyle.ALIGN_MULTILINE_PARAMETERS_IN_CALLS,
                StandardCodeStyle.ALIGN_MULTILINE_CHAINED_METHODS,
                RsCodeStyle.ALIGN_TYPE_PARAMS,
                RsCodeStyle.INDENT_WHERE_CLAUSE,
                RsCodeStyle.ALIGN_WHERE_BOUNDS
            );

        description.page(StandardCodeStylePages.BLANK_LINES)
            .sample(RustLocalize.codestyleBlanklines(), RsFileType.INSTANCE)
            .add(
                StandardCodeStyle.KEEP_BLANK_LINES_IN_DECLARATIONS,
                StandardCodeStyle.KEEP_BLANK_LINES_IN_CODE,
                RsCodeStyle.MIN_NUMBER_OF_BLANKS_BETWEEN_ITEMS
            );

        description.page(StandardCodeStylePages.CODE_GENERATION)
            .add(
                StandardCodeStyle.LINE_COMMENT_AT_FIRST_COLUMN,
                StandardCodeStyle.LINE_COMMENT_ADD_SPACE,
                StandardCodeStyle.BLOCK_COMMENT_AT_FIRST_COLUMN
            );
    }
}
