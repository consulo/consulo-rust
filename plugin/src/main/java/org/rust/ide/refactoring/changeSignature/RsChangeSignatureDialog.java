/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */
package org.rust.ide.refactoring.changeSignature;

import consulo.annotation.access.RequiredReadAction;
import consulo.document.event.DocumentEvent;
import consulo.document.event.DocumentListener;
import consulo.language.editor.refactoring.BaseRefactoringProcessor;
import consulo.language.editor.refactoring.changeSignature.CallerChooserBase;
import consulo.language.editor.refactoring.changeSignature.ChangeSignatureDialogBase;
import consulo.language.editor.refactoring.changeSignature.FormParameterRowEditor;
import consulo.language.editor.refactoring.changeSignature.MethodDescriptor;
import consulo.language.editor.refactoring.changeSignature.MethodNodeBase;
import consulo.language.editor.refactoring.changeSignature.ParameterInfo;
import consulo.language.editor.refactoring.changeSignature.ParameterRowEditor;
import consulo.language.editor.refactoring.changeSignature.ParameterTableModelItemBase;
import consulo.language.editor.refactoring.localize.RefactoringLocalize;
import consulo.language.editor.refactoring.ui.ComboBoxVisibilityPanel;
import consulo.language.editor.ui.VisibilityPanelBase;
import consulo.language.file.LanguageFileType;
import consulo.language.psi.PsiCodeFragment;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import consulo.ui.CheckBox;
import consulo.ui.Component;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.ui.layout.HorizontalLayout;
import consulo.ui.layout.VerticalLayout;
import org.jspecify.annotations.Nullable;
import org.rust.lang.RsFileType;
import org.rust.lang.core.imports.ImportUtils;
import org.rust.lang.core.names.RsNamesValidator;
import org.rust.lang.core.psi.RsFunction;
import org.rust.lang.core.psi.RsPsiManager;
import org.rust.lang.core.psi.RsTypeReference;
import org.rust.lang.core.psi.RsVis;
import org.rust.lang.core.psi.ext.RsItemsOwner;
import org.rust.lang.core.psi.ext.RsMod;
import org.rust.lang.core.psi.impl.RsCodeFragment;
import org.rust.lang.core.psi.impl.RsExpressionCodeFragment;
import org.rust.lang.core.psi.impl.RsPsiFactory;
import org.rust.lang.core.psi.impl.RsTypeReferenceCodeFragment;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class RsChangeSignatureDialog {
    private static @Nullable Consumer<RsChangeFunctionSignatureConfig> MOCK = null;

    private RsChangeSignatureDialog() {
    }

    @RequiredUIAccess
    public static void showChangeFunctionSignatureDialog(Project project, RsChangeFunctionSignatureConfig config) {
        if (org.rust.openapiext.OpenApiUtil.isUnitTestMode()) {
            Consumer<RsChangeFunctionSignatureConfig> mock = MOCK;
            if (mock == null) {
                throw new IllegalStateException("You should set mock UI via `withMockChangeFunctionSignature`");
            }
            mock.accept(config);
            RsChangeSignatureProcessor.runChangeSignatureRefactoring(config);
        }
        else {
            new ChangeSignatureDialogImpl(project, new SignatureDescriptor(config)).showAsync();
        }
    }

    public static void withMockChangeFunctionSignature(Consumer<RsChangeFunctionSignatureConfig> mock, Runnable action) {
        MOCK = mock;
        try {
            action.run();
        }
        finally {
            MOCK = null;
        }
    }

    private static class SignatureParameter implements ParameterInfo {
        private final Parameter myParameter;

        SignatureParameter(Parameter parameter) {
            myParameter = parameter;
        }

        public Parameter getParameter() {
            return myParameter;
        }

        @Override
        public String getName() {
            return myParameter.getPatText();
        }

        @Override
        public int getOldIndex() {
            return myParameter.getIndex();
        }

        @Override
        public String getDefaultValue() {
            return myParameter.getDefaultValue().getText();
        }

        @Override
        public void setName(@Nullable String name) {
            if (name != null) {
                myParameter.setPatText(name);
            }
        }

        @Override
        public String getTypeText() {
            return myParameter.getType().getText();
        }

        @Override
        public boolean isUseAnySingleVariable() {
            return false;
        }

        @Override
        public void setUseAnySingleVariable(boolean b) {
        }
    }

    private static class SignatureDescriptor implements MethodDescriptor<SignatureParameter, String> {
        private final RsChangeFunctionSignatureConfig myConfig;
        private final RsFunction myFunction;
        private final String myVisibility;
        private final boolean myAllowsVisibilityChange;

        @RequiredReadAction
        SignatureDescriptor(RsChangeFunctionSignatureConfig config) {
            myConfig = config;
            myFunction = config.getFunction();
            RsVis visibility = config.getVisibility();
            myVisibility = visibility != null ? visibility.getText() : "";
            myAllowsVisibilityChange = config.getAllowsVisibilityChange();
        }

        public RsChangeFunctionSignatureConfig getConfig() {
            return myConfig;
        }

        public RsFunction getFunction() {
            return myFunction;
        }

        @Override
        public String getName() {
            return myConfig.getName();
        }

        @Override
        public List<SignatureParameter> getParameters() {
            List<SignatureParameter> result = new ArrayList<>();
            for (Parameter p : myConfig.getParameters()) {
                result.add(new SignatureParameter(p));
            }
            return result;
        }

        @Override
        public int getParametersCount() {
            return myConfig.getParameters().size();
        }

        @Override
        public PsiElement getMethod() {
            return myConfig.getFunction();
        }

        @Override
        public String getVisibility() {
            return myVisibility;
        }

        @Override
        public boolean canChangeVisibility() {
            return myAllowsVisibilityChange;
        }

        @Override
        public boolean canChangeParameters() {
            return true;
        }

        @Override
        public boolean canChangeName() {
            return true;
        }

        @Override
        public ReadWriteOption canChangeReturnType() {
            return ReadWriteOption.ReadWrite;
        }
    }

    private static class ModelItem extends ParameterTableModelItemBase<SignatureParameter> {
        ModelItem(RsMod importContext, SignatureParameter parameter) {
            super(
                parameter,
                createTypeCodeFragment(importContext, parameter.getParameter().parseTypeReference()),
                createExprCodeFragment(importContext)
            );
        }

        @Override
        public boolean isEllipsisType() {
            return false;
        }
    }

    private static class ChangeSignatureDialogImpl
        extends ChangeSignatureDialogBase<SignatureParameter, RsFunction, String, SignatureDescriptor, ModelItem> {

        private @Nullable RsPsiFactory myFactory;
        private @Nullable RsMod myImportContext;
        private volatile boolean myAsync;
        private volatile boolean myUnsafe;

        ChangeSignatureDialogImpl(Project project, SignatureDescriptor descriptor) {
            super(project, descriptor, false, descriptor.getFunction());
            myAsync = descriptor.getConfig().isAsync();
            myUnsafe = descriptor.getConfig().isUnsafe();
        }

        private RsChangeFunctionSignatureConfig getConfig() {
            return myMethod.getConfig();
        }

        private RsPsiFactory getFactory() {
            RsPsiFactory factory = myFactory;
            if (factory == null) {
                factory = new RsPsiFactory(myProject);
                myFactory = factory;
            }
            return factory;
        }

        private RsMod getImportContext() {
            RsMod importContext = myImportContext;
            if (importContext == null) {
                importContext = ImportUtils.createVirtualImportContext(myMethod.getFunction());
                myImportContext = importContext;
            }
            return importContext;
        }

        @Override
        protected LanguageFileType getFileType() {
            return RsFileType.INSTANCE;
        }

        @Override
        @RequiredUIAccess
        protected Component createNorthComponent() {
            Component north = super.createNorthComponent();

            CheckBox asyncBox = CheckBox.create(RustLocalize.checkboxAsync(), myAsync);
            asyncBox.addValueListener(event -> {
                myAsync = asyncBox.getValueOrError();
                updateSignature();
            });

            CheckBox unsafeBox = CheckBox.create(RustLocalize.checkboxUnsafe(), myUnsafe);
            unsafeBox.addValueListener(event -> {
                myUnsafe = unsafeBox.getValueOrError();
                updateSignature();
            });

            return VerticalLayout.create()
                .add(north)
                .add(HorizontalLayout.create().add(asyncBox).add(unsafeBox));
        }

        @Override
        protected ModelItem createItem(@Nullable SignatureParameter parameter) {
            SignatureParameter info = parameter;
            if (info == null) {
                info = new SignatureParameter(new Parameter(
                    getFactory(),
                    "p" + getItems().size(),
                    new ParameterProperty.Empty<>()
                ));
            }
            return new ModelItem(getImportContext(), info);
        }

        @Override
        @RequiredUIAccess
        protected ParameterRowEditor createRowEditor(ModelItem item) {
            FormParameterRowEditor editor = new FormParameterRowEditor(myProject);
            editor.addText(RustLocalize.columnNamePattern(), item.parameter.getName(), getFileType(), item.parameter::setName);
            editor.addCodeFragment(RefactoringLocalize.columnNameType(), item.typeCodeFragment, getFileType());
            if (item.parameter.getOldIndex() < 0) {
                editor.nextRow();
                editor.addCodeFragment(RefactoringLocalize.columnNameDefaultValue(), item.defaultValueCodeFragment, getFileType());
            }
            return editor;
        }

        @Override
        @RequiredUIAccess
        protected LocalizeValue getRowPresentation(ModelItem item) {
            StringBuilder builder = new StringBuilder(item.parameter.getName());
            String type = getFragmentText(item.typeCodeFragment);
            if (!type.isEmpty()) {
                builder.append(": ").append(type);
            }
            String defaultValue = getFragmentText(item.defaultValueCodeFragment);
            if (!defaultValue.isEmpty()) {
                builder.append(" = ").append(defaultValue);
            }
            return LocalizeValue.of(builder.toString());
        }

        @Override
        protected BaseRefactoringProcessor createRefactoringProcessor() {
            return new RsChangeSignatureProcessor(getProject(), getConfig().createChangeInfo());
        }

        @Override
        protected PsiCodeFragment createReturnTypeCodeFragment() {
            RsFunction function = myMethod.getFunction();
            return createTypeCodeFragment(
                getImportContext(),
                function.getRetType() != null ? function.getRetType().getTypeReference() : null
            );
        }

        @Override
        protected @Nullable CallerChooserBase<RsFunction> createCallerChooser(
            LocalizeValue title,
            @Nullable MethodNodeBase<RsFunction> previousRoot,
            Consumer<Set<RsFunction>> callback
        ) {
            return null;
        }

        @Override
        @RequiredUIAccess
        protected @Nullable LocalizeValue validateAndCommitData() {
            Supplier<LocalizeValue> commit = this::commitData;
            LocalizeValue error = myProject.getApplication().runReadAction(commit);
            return error.isEmpty() ? null : error;
        }

        @RequiredReadAction
        private LocalizeValue commitData() {
            RsChangeFunctionSignatureConfig config = getConfig();
            config.getFunction().getProject().getService(RsPsiManager.class).incRustStructureModificationCount();

            String functionName = getMethodName();
            if (!validateName(functionName)) {
                return RustLocalize.dialogMessageFunctionNameMustBeValidRustIdentifier();
            }
            config.setName(functionName);

            RsTypeReference returnType;
            if (getFragmentText(myReturnTypeCodeFragment).isEmpty()) {
                returnType = getFactory().createType("()");
            }
            else {
                returnType = myReturnTypeCodeFragment instanceof RsTypeReferenceCodeFragment fragment ? fragment.getTypeReference() : null;
            }
            if (returnType == null) {
                return RustLocalize.dialogMessageFunctionReturnTypeMustBeValidRustType();
            }
            config.setReturnTypeDisplay(returnType);

            if (config.getAllowsVisibilityChange()) {
                String visibilityText = getVisibility();
                if (visibilityText == null || visibilityText.isBlank()) {
                    config.setVisibility(null);
                }
                else {
                    RsVis visibility = getFactory().tryCreateVis(visibilityText);
                    if (visibility == null) {
                        return RustLocalize.dialogMessageFunctionVisibilityMustBeValidVisibilitySpecifier();
                    }
                    config.setVisibility(visibility);
                }
            }

            config.setAsync(myAsync);
            config.setUnsafe(myUnsafe);

            List<Parameter> parameters = config.getParameters();
            parameters.clear();
            for (ModelItem item : getItems()) {
                Parameter parameter = item.parameter.getParameter();
                if (item.typeCodeFragment instanceof RsTypeReferenceCodeFragment fragment) {
                    parameter.setType(ParameterProperty.fromText(fragment.getTypeReference(), fragment.getText()));
                }
                if (item.defaultValueCodeFragment instanceof RsExpressionCodeFragment fragment) {
                    parameter.setDefaultValue(ParameterProperty.fromText(fragment.getExpr(), fragment.getText()));
                }
                parameters.add(parameter);
            }

            for (int index = 0; index < parameters.size(); index++) {
                Parameter parameter = parameters.get(index);
                if (!parameter.hasValidPattern()) {
                    return RustLocalize.dialogMessageParameterHasInvalidPattern(index);
                }
                if (parameter.getType() instanceof ParameterProperty.Empty) {
                    return RustLocalize.dialogMessagePleaseEnterTypeForParameter(index);
                }
                if (parameter.getType() instanceof ParameterProperty.Invalid) {
                    return RustLocalize.dialogMessageTypeEnteredForParameterInvalid(index);
                }
                if (parameter.getDefaultValue() instanceof ParameterProperty.Invalid) {
                    return RustLocalize.dialogMessageDefaultValueEnteredForParameterInvalid(index);
                }
            }

            return LocalizeValue.empty();
        }

        @Override
        @RequiredReadAction
        protected String calculateSignature() {
            List<String> parameters = new ArrayList<>();
            for (ModelItem item : getItems()) {
                parameters.add(item.parameter.getName() + ": " + item.typeCodeFragment.getText().trim());
            }

            PsiCodeFragment returnTypeFragment = myReturnTypeCodeFragment;
            String returnType = returnTypeFragment == null ? "" : returnTypeFragment.getText().trim();
            if (returnType.equals("()")) {
                returnType = "";
            }

            String visibility = getVisibility();
            return getConfig().signature(
                visibility == null ? "" : visibility.trim(),
                myAsync,
                myUnsafe,
                getMethodName(),
                parameters,
                returnType
            );
        }

        @Override
        @RequiredUIAccess
        protected VisibilityPanelBase<String> createVisibilityControl() {
            String[] hints = createVisibilityHints(myMethod.getVisibility());
            LocalizeValue[] names = new LocalizeValue[hints.length];
            for (int i = 0; i < hints.length; i++) {
                names[i] = hints[i].isEmpty() ? LocalizeValue.localizeTODO("private") : LocalizeValue.of(hints[i]);
            }
            return new ComboBoxVisibilityPanel<>(RustLocalize.visibility(), hints, names);
        }

        private static String[] createVisibilityHints(String initialVisibility) {
            Set<String> hints = new LinkedHashSet<>();
            hints.add(initialVisibility);
            hints.add("");
            hints.add("pub");
            hints.add("pub(crate)");
            hints.add("pub(super)");
            return hints.toArray(new String[0]);
        }
    }

    private static PsiCodeFragment createTypeCodeFragment(RsMod importContext, @Nullable RsTypeReference type) {
        return createCodeFragment(
            importContext,
            importTarget -> new RsTypeReferenceCodeFragment(
                importContext.getProject(),
                type != null ? type.getText() : "",
                importTarget,
                importTarget
            )
        );
    }

    private static PsiCodeFragment createExprCodeFragment(RsMod importContext) {
        return createCodeFragment(
            importContext,
            importTarget -> new RsExpressionCodeFragment(importContext.getProject(), "", importTarget, importTarget)
        );
    }

    private static PsiCodeFragment createCodeFragment(RsMod importContext, Function<RsItemsOwner, RsCodeFragment> factory) {
        RsCodeFragment fragment = factory.apply(importContext);
        consulo.document.Document document = fragment.getViewProvider().getDocument();
        if (document != null) {
            document.addDocumentListener(new DocumentListener() {
                @Override
                public void documentChanged(DocumentEvent event) {
                    PsiDocumentManager.getInstance(importContext.getProject()).commitDocument(document);
                }
            });
        }
        return fragment;
    }

    private static boolean validateName(String name) {
        return !name.isBlank() && RsNamesValidator.isValidRustVariableIdentifier(name);
    }
}
