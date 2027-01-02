/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */
package org.rust.ide.intentions.addFmtStringArgument;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.editor.intention.preview.IntentionPreviewInfo;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import consulo.ui.annotation.RequiredUIAccess;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.ide.intentions.RsElementBaseIntentionAction;
import org.rust.ide.intentions.util.macros.IntentionInMacroUtil;
import org.rust.ide.intentions.util.macros.InvokeInside;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.macros.MacroExpansionContextUtil;
import org.rust.lang.core.psi.MacroBraces;
import org.rust.lang.core.psi.RsElementTypes;
import org.rust.lang.core.psi.RsExpr;
import org.rust.lang.core.psi.RsFormatMacroArg;
import org.rust.lang.core.psi.RsFormatMacroArgument;
import org.rust.lang.core.psi.RsLitExpr;
import org.rust.lang.core.psi.RsMacroCall;
import org.rust.lang.core.psi.ext.RsElement;
import org.rust.lang.core.psi.ext.impl.RsElementUtil;
import org.rust.lang.core.psi.ext.impl.RsMacroCallUtil;
import org.rust.lang.core.psi.impl.RsExpressionCodeFragment;
import org.rust.lang.core.psi.impl.RsPsiFactory;
import org.rust.openapiext.OpenApiUtil;
import org.rust.openapiext.ui.EditorExt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AddFmtStringArgumentIntention extends RsElementBaseIntentionAction<AddFmtStringArgumentIntention.Context> {
    @Override
    @Nonnull
    public String getId() {
        return "rust.AddFmtStringArgumentIntention";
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
        return RustLocalize.intentionAddFmtStringArgumentDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionAddFmtStringArgumentBefore(),
            RustLocalize.intentionAddFmtStringArgumentAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return RustLocalize.intentionNameAddFormatStringArgument();
    }

    @Override
    @Nonnull
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_EXPANSION;
    }

    @Override
    @Nonnull
    public InvokeInside getFunctionLikeMacroHandlingStrategy() {
        return InvokeInside.MACRO_EXPANSION;
    }

    @Override
    public boolean startInWriteAction() {
        return false;
    }

    @Override
    @Nonnull
    public PsiFile getElementToMakeWritable(@Nonnull PsiFile currentFile) {
        return currentFile;
    }

    public static class Context {
        @Nonnull
        public final RsLitExpr literal;
        @Nonnull
        public final RsMacroCall macroCall;

        public Context(@Nonnull RsLitExpr literal, @Nonnull RsMacroCall macroCall) {
            this.literal = literal;
            this.macroCall = macroCall;
        }
    }

    @Override
    @Nullable
    public Context findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        if (element.getNode().getElementType() != RsElementTypes.STRING_LITERAL) return null;
        RsLitExpr literal = RsElementUtil.ancestorOrSelf(element, RsLitExpr.class);
        if (literal == null) return null;

        // Caret must be inside a literal, not right before or right after it
        if (!RsElementUtil.containsOffset(literal, editor.getCaretModel().getOffset())) return null;

        RsMacroCall macroCall = RsElementUtil.ancestorOrSelf(literal, RsMacroCall.class);
        if (macroCall == null) return null;
        if (!MacroExpansionContextUtil.isExprOrStmtContext(macroCall) || !FORMAT_MACROS.contains(RsMacroCallUtil.getMacroName(macroCall)))
            return null;

        return new Context(literal, macroCall);
    }

    @Override
    @RequiredUIAccess
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        RsElement macroCallExpr = (RsElement) ctx.macroCall.getParent();
        if (macroCallExpr == null) return;

        RsLitExpr literal = ctx.literal;
        if (!RsElementUtil.containsOffset(literal, editor.getCaretModel().getOffset())) return;

        int caretOffsetInLiteral = editor.getCaretModel().getOffset() - literal.getTextOffset() - 1;
        if (caretOffsetInLiteral < 0) return;

        String oldString = literal.getText().replace("\"", "");
        String oldStringUntilCaret = oldString.substring(0, caretOffsetInLiteral);
        Pattern placeholderRegex = Pattern.compile("\\{(:[a-zA-Z0-9.,?]*)?}");

        Matcher matcher = placeholderRegex.matcher(oldStringUntilCaret);
        int placeholderNumber = 0;
        while (matcher.find()) {
            placeholderNumber++;
        }

        RsExpressionCodeFragment codeFragment = new RsExpressionCodeFragment(project, CODE_FRAGMENT_TEXT, macroCallExpr);

        if (OpenApiUtil.isUnitTestMode()) {
            addFmtStringArgument(project, editor, ctx, codeFragment, caretOffsetInLiteral, placeholderNumber);
        } else {
            int finalPlaceholderNumber = placeholderNumber;
            RsAddFmtStringArgumentPopup.show(editor, project, codeFragment, () ->
                addFmtStringArgument(project, editor, ctx, codeFragment, caretOffsetInLiteral, finalPlaceholderNumber)
            );
        }
    }

    @RequiredUIAccess
    private void addFmtStringArgument(
        @Nonnull Project project,
        @Nonnull Editor editor,
        @Nonnull Context ctx,
        @Nonnull RsExpressionCodeFragment codeFragment,
        int caretOffsetInLiteral,
        int placeholderNumber
    ) {
        RsPsiFactory psiFactory = new RsPsiFactory(project);

        RsMacroCall macroCall = ctx.macroCall;
        RsFormatMacroArgument argument = macroCall.getFormatMacroArgument();
        if (argument == null) return;
        List<? extends RsFormatMacroArg> arguments = argument.getFormatMacroArgList();

        String newPlaceholder = "{}";
        String oldString = ctx.literal.getText().replace("\"", "");
        String prefix = oldString.substring(0, caretOffsetInLiteral);
        String suffix = oldString.substring(caretOffsetInLiteral);
        String newString = "\"" + prefix + newPlaceholder + suffix + "\"";
        RsExpr newArgExpr = codeFragment.getExpr();
        if (newArgExpr == null) return;
        String newArgument = newArgExpr.getText();

        List<String> newArgs;
        if (arguments.size() == 1) {
            newArgs = Arrays.asList(newString, newArgument);
        } else {
            int literalPosition = -1;
            for (int i = 0; i < arguments.size(); i++) {
                if (arguments.get(i).getExpr() == ctx.literal) {
                    literalPosition = i;
                    break;
                }
            }
            if (literalPosition < 0) return;

            List<String> argsBeforeLiteral = new ArrayList<>();
            for (int i = 0; i < literalPosition; i++) {
                argsBeforeLiteral.add(arguments.get(i).getText());
            }
            List<String> argsAfterLiteral = new ArrayList<>();
            for (int i = literalPosition + 1; i < arguments.size(); i++) {
                argsAfterLiteral.add(arguments.get(i).getText());
            }

            List<String> newArgsAfterLiteral = new ArrayList<>();
            newArgsAfterLiteral.addAll(argsAfterLiteral.subList(0, Math.min(placeholderNumber, argsAfterLiteral.size())));
            newArgsAfterLiteral.add(newArgument);
            if (placeholderNumber < argsAfterLiteral.size()) {
                newArgsAfterLiteral.addAll(argsAfterLiteral.subList(placeholderNumber, argsAfterLiteral.size()));
            }

            newArgs = new ArrayList<>();
            newArgs.addAll(argsBeforeLiteral);
            newArgs.add(newString);
            newArgs.addAll(newArgsAfterLiteral);
        }

        MacroBraces bracesKind = RsMacroCallUtil.getBracesKind(macroCall);
        if (bracesKind == null) return;
        RsMacroCall newMacroCall = psiFactory.createMacroCall(
            MacroExpansionContextUtil.getExpansionContext(macroCall),
            bracesKind,
            RsMacroCallUtil.getMacroName(macroCall),
            newArgs.toArray(new String[0])
        );

        OpenApiUtil.runWriteCommandAction(project, getName(), () -> {
            IntentionInMacroUtil.finishActionInMacroExpansionCopy(editor);
            RsMacroCall inserted = (RsMacroCall) macroCall.replace(newMacroCall);
            EditorExt.moveCaretToOffset(editor, inserted, editor.getCaretModel().getOffset() + newPlaceholder.length());
        });
    }

    @Nonnull
    @Override
    protected IntentionPreviewInfo generatePreview(@Nonnull IntentionContext previewContext) {
        return IntentionPreviewInfo.EMPTY;
    }

    private static final Set<String> FORMAT_MACROS = new HashSet<>(Arrays.asList(
        "format", "write", "writeln", "print", "println", "eprint", "eprintln", "format_args"
    ));

    @Nonnull
    public static String CODE_FRAGMENT_TEXT = "";
}
