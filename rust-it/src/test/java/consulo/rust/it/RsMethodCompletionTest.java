/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package consulo.rust.it;

import consulo.application.ReadAction;
import consulo.it.HeadlessProjectExtension;
import consulo.it.HeadlessProjects;
import consulo.language.editor.completion.lookup.LookupElementPresentation;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.rust.it.flow.RsFlowTesting;
import consulo.rust.it.support.CollectingResultSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.rust.ide.completion.RsCommonCompletionProvider;
import org.rust.lang.core.completion.RsCompletionContext;
import org.rust.lang.core.psi.RsMethodCall;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Method completion after a dot, by the provider the IDE runs for {@code receiver.}: the variants and the type text of
 * each, which is rendered with the type parameters of the receiver substituted.
 */
@ExtendWith(HeadlessProjectExtension.class)
public class RsMethodCompletionTest {
    @Test
    public void typeParametersOfTheReceiverAreSubstitutedInTheTypeText(HeadlessProjects projects) throws Exception {
        // a stack overflow until the substituting renderer rendered the parameter's reference with itself again
        Map<String, String> variants = completeMethods(projects, """
            struct Wrapper<T> { value: T }
            impl<T> Wrapper<T> {
                fn get(&self) -> T { loop {} }
                fn all(&self) -> Wrapper<T> { loop {} }
            }
            fn main() {
                let w: Wrapper<u8> = Wrapper { value: 1 };
                w.get();
            }
            """);
        assertThat(variants).containsEntry("get", "u8").containsEntry("all", "Wrapper<u8>");
    }

    /** The methods completed at the first method call of {@code text}, with their type text. */
    private static Map<String, String> completeMethods(HeadlessProjects projects, String text) throws Exception {
        try (RsFlowTesting.CargoSource source = RsFlowTesting.openCargoSource(projects, text)) {
            return ReadAction.compute(() -> {
                RsMethodCall call = PsiTreeUtil.findChildOfType(source.getFile(), RsMethodCall.class);
                assertThat(call).isNotNull();
                Map<String, String> variants = new LinkedHashMap<>();
                RsCommonCompletionProvider.INSTANCE.addMethodAndFieldCompletion(call, new CollectingResultSet(element -> {
                    LookupElementPresentation presentation = new LookupElementPresentation();
                    element.renderElement(presentation);
                    variants.put(element.getLookupString(), presentation.getTypeText());
                }), new RsCompletionContext(call, null, false));
                return variants;
            });
        }
    }
}
