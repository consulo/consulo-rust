/*
 * Copyright 2013-2026 consulo.io
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package consulo.rust.it;

import consulo.application.ReadAction;
import consulo.application.WriteAction;
import consulo.application.internal.TransferredWriteActionService;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.codeStyle.CodeStyleManager;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.CodeStyleSettingsManager;
import consulo.language.codeStyle.internal.state.CodeStyleSchemeState;
import consulo.language.codeStyle.internal.state.CodeStyleXml;
import consulo.language.codeStyle.property.CodeStyleDescription;
import consulo.language.codeStyle.property.CodeStyleProperty;
import consulo.language.codeStyle.property.CodeStyleValues;
import consulo.language.codeStyle.property.StandardCodeStyle;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiFile;
import consulo.project.Project;
import consulo.undoRedo.CommandProcessor;
import consulo.util.jdom.JDOMUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.rust.ide.formatter.settings.RsCodeStyle;
import org.rust.lang.RsLanguage;

import java.io.StringReader;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The code style of Rust, from the saved state to the text the built-in formatter makes.
 *
 * @author VISTALL
 * @since 2026-12-28
 */
@ExtendWith(HeadlessProjectExtension.class)
public class RustCodeStyleTest {
    /**
     * As the versions before the properties have written it.
     */
    private static final String OLD_XML = """
        <value version="173">
          <RsCodeStyleSettings>
            <option name="ALIGN_RET_TYPE" value="false" />
            <option name="ALLOW_ONE_LINE_MATCH" value="true" />
            <option name="MIN_NUMBER_OF_BLANKS_BETWEEN_ITEMS" value="2" />
          </RsCodeStyleSettings>
          <codeStyleSettings language="Rust">
            <option name="RIGHT_MARGIN" value="80" />
            <option name="ALIGN_MULTILINE_CHAINED_METHODS" value="true" />
            <indentOptions>
              <option name="INDENT_SIZE" value="2" />
            </indentOptions>
          </codeStyleSettings>
        </value>
        """;

    private static int ourFileCount;

    @Test
    public void oldSettingsAreRead() throws Exception {
        CodeStyleSettings settings = new CodeStyleSettings();
        settings.loadState(CodeStyleXml.readScheme(JDOMUtil.load(new StringReader(OLD_XML))));
        CodeStyleValues values = settings.getValues(RsLanguage.INSTANCE);
        assertThat(values.get(RsCodeStyle.ALIGN_RET_TYPE)).isFalse();
        assertThat(values.get(RsCodeStyle.ALLOW_ONE_LINE_MATCH)).isTrue();
        assertThat(values.get(RsCodeStyle.MIN_NUMBER_OF_BLANKS_BETWEEN_ITEMS)).isEqualTo(2);
        assertThat(values.get(RsCodeStyle.ALIGN_WHERE_BOUNDS)).as("a default of the property").isTrue();
        assertThat(values.get(StandardCodeStyle.RIGHT_MARGIN)).isEqualTo(80);
        assertThat(values.get(StandardCodeStyle.ALIGN_MULTILINE_CHAINED_METHODS)).isTrue();
        assertThat(values.get(StandardCodeStyle.INDENT_SIZE)).isEqualTo(2);
        assertThat(values.get(StandardCodeStyle.CONTINUATION_INDENT_SIZE)).as("a default of the language").isEqualTo(4);

        CodeStyleSchemeState state = settings.getState();
        assertThat(state.xml).as("nothing is left as xml").isNull();
        CodeStyleSettings again = new CodeStyleSettings();
        again.loadState(state);
        // not the settings as a whole: they have the ones of the other plugins on the classpath too
        assertThat(again.getValues(RsLanguage.INSTANCE).isSame(values)).as("the same after a save").isTrue();
    }

    @Test
    public void nothingIsWrittenForDefaults() {
        CodeStyleSchemeState state = new CodeStyleSettings().getState();
        assertThat(state.getGroup("RsCodeStyleSettings")).isNull();
        assertThat(state.getLanguage("Rust")).isNull();
    }

    /**
     * Options which are on the page, and what they do.
     */
    static Stream<Arguments> options() {
        return Stream.of(
            Arguments.of("SPACE_AROUND_ASSOC_TYPE_BINDING", "true", """
                fn a<T: Iterator<Item=i32>>(t: T) {}
                """, """
                fn a<T: Iterator<Item = i32>>(t: T) {}
                """),
            Arguments.of("ALIGN_RET_TYPE", "false", """
                fn a(b: i32,
                     c: i32)
                     -> i32 {
                    b + c
                }
                """, """
                fn a(b: i32,
                     c: i32)
                    -> i32 {
                    b + c
                }
                """),
            Arguments.of("ALIGN_WHERE_CLAUSE", "true", """
                fn a<T>(t: T)
                    where T: Clone {}
                """, """
                fn a<T>(t: T)
                        where T: Clone {}
                """),
            Arguments.of("INDENT_WHERE_CLAUSE", "false", """
                fn a<T>(t: T)
                    where T: Clone {}
                """, """
                fn a<T>(t: T)
                where T: Clone {}
                """),
            Arguments.of("ALIGN_WHERE_BOUNDS", "false", """
                fn a<T, U>(t: T, u: U)
                    where T: Clone,
                          U: Clone {}
                """, """
                fn a<T, U>(t: T, u: U)
                    where T: Clone,
                        U: Clone {}
                """),
            Arguments.of("ALIGN_TYPE_PARAMS", "true", """
                fn a<T,
                    U>(t: T, u: U) {}
                """, """
                fn a<T,
                     U>(t: T, u: U) {}
                """),
            Arguments.of("ALIGN_MULTILINE_PARAMETERS", "false", """
                fn a(b: i32,
                     c: i32) {}
                """, """
                fn a(b: i32,
                    c: i32) {}
                """),
            Arguments.of("ALIGN_MULTILINE_PARAMETERS_IN_CALLS", "false", """
                fn a() {
                    b(1,
                      2);
                }
                """, """
                fn a() {
                    b(1,
                        2);
                }
                """),
            Arguments.of("KEEP_BLANK_LINES_IN_CODE", "0", """
                fn a() {
                    let b = 1;

                    let c = 2;
                }
                """, """
                fn a() {
                    let b = 1;
                    let c = 2;
                }
                """),
            Arguments.of("MIN_NUMBER_OF_BLANKS_BETWEEN_ITEMS", "2", """
                fn a() {}

                fn b() {}
                """, """
                fn a() {}


                fn b() {}
                """)
        );
    }

    @ParameterizedTest(name = "{0}={1}")
    @MethodSource("options")
    public void optionIsUsed(String name, String value, String before, String after, CodeInsightTestFixture fixture) throws Exception {
        CodeStyleSettings settings = new CodeStyleSettings();
        assertThat(format(fixture, before, settings)).as("with the defaults").isEqualTo(before);

        set(settings, name, value);
        assertThat(format(fixture, before, settings)).isEqualTo(after);
    }

    /**
     * Options which keep something the formatter changes else.
     */
    static Stream<Arguments> keepingOptions() {
        return Stream.of(
            Arguments.of("ALLOW_ONE_LINE_MATCH", """
                fn a(b: i32) -> i32 {
                    match b { 1 => 2, _ => 3 }
                }
                """),
            Arguments.of("PRESERVE_PUNCTUATION", """
                struct A {
                    b: i32
                }
                """)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keepingOptions")
    public void optionKeepsText(String name, String text, CodeInsightTestFixture fixture) throws Exception {
        CodeStyleSettings settings = new CodeStyleSettings();
        assertThat(format(fixture, text, settings)).as("with the defaults").isNotEqualTo(text);

        set(settings, name, "true");
        assertThat(format(fixture, text, settings)).isEqualTo(text);
    }

    private static void set(CodeStyleSettings settings, String name, String value) {
        CodeStyleProperty<?> property = RsCodeStyle.GROUP.findProperty(name);
        if (property == null) {
            property = StandardCodeStyle.GROUP.findProperty(name);
        }
        assertThat(property).as(name).isNotNull();
        assertThat(property.setFromText(settings.getValues(RsLanguage.INSTANCE), value)).as(value).isTrue();
        assertThat(isOnPage(property)).as("on a page").isTrue();
    }

    private static boolean isOnPage(CodeStyleProperty<?> property) {
        return CodeStyleDescription.forLanguage(RsLanguage.INSTANCE).getPages().stream()
            .flatMap(page -> page.getSections().stream())
            .flatMap(section -> section.getRows().stream())
            .anyMatch(row -> row.property() == property);
    }

    private static String format(CodeInsightTestFixture fixture, String text, CodeStyleSettings settings) throws Exception {
        Project project = fixture.getProject();
        PsiFile file = fixture.addFileToProject("src/f" + ourFileCount++ + "/dune.rs", text);
        CodeStyleSettingsManager manager = CodeStyleSettingsManager.getInstance(project);
        manager.setTemporarySettings(settings);
        try {
            WriteAction.run(() -> project.getApplication()
                .getInstance(TransferredWriteActionService.class)
                .runOnEdtWithTransferredWriteActionAndWait(() -> CommandProcessor.getInstance().newCommand().project(project)
                    .run(() -> CodeStyleManager.getInstance(project).reformatText(file, 0, file.getTextLength()))));
        }
        finally {
            manager.dropTemporarySettings();
        }
        return ReadAction.compute(() -> PsiDocumentManager.getInstance(project).getDocument(file).getText());
    }
}
