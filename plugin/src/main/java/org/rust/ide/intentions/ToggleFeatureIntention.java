/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.intentions;

import consulo.codeEditor.Editor;
import consulo.language.Language;
import consulo.language.editor.intention.HighPriorityAction;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.editor.intention.preview.IntentionPreviewInfo;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.rust.RsBundle;
import org.rust.cargo.api.model.CargoProject;
import org.rust.cargo.api.model.CargoProjectsUtil;
import org.rust.cargo.api.workspace.CargoWorkspace;
import org.rust.cargo.api.workspace.FeatureState;
import org.rust.cargo.api.workspace.PackageFeature;
import org.rust.cargo.api.workspace.PackageOrigin;
import org.rust.ide.intentions.util.macros.InvokeInside;
import org.rust.lang.RsFileType;
import org.rust.lang.RsLanguage;
import org.rust.lang.core.RsPsiPattern;
import org.rust.lang.core.macros.RsExpandedElementUtil;
import org.rust.lang.core.psi.RsMetaItem;
import org.rust.lang.core.psi.ext.RsElement;
import org.rust.lang.core.psi.ext.impl.PsiElementExt;
import org.rust.lang.core.psi.ext.impl.RsElementExtUtil;
import org.rust.lang.core.psi.ext.impl.RsElementUtil;
import org.rust.lang.core.psi.ext.impl.RsLitExprUtil;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class ToggleFeatureIntention extends RsElementBaseIntentionAction<ToggleFeatureIntention.Context> implements HighPriorityAction {
    @Override
    @Nonnull
    public String getId() {
        return "rust.ToggleFeatureIntention";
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
        return RustLocalize.intentionToggleFeatureDescription();
    }

    @Override
    @Nonnull
    public List<IntentionExample> getExamples() {
        return List.of(new IntentionExample(
            RsFileType.INSTANCE,
            RustLocalize.intentionToggleFeatureBefore(),
            RustLocalize.intentionToggleFeatureAfter()
        ));
    }

    @Override
    @Nonnull
    public LocalizeValue getName() {
        return LocalizeValue.of(RsBundle.message("intention.Rust.ToggleFeatureIntention.family.name"));
    }

    @Nonnull
    @Override
    public InvokeInside getAttributeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    @Nonnull
    @Override
    public InvokeInside getFunctionLikeMacroHandlingStrategy() {
        return InvokeInside.MACRO_CALL;
    }

    public static class Context {
        private final String myFeatureName;
        private final RsElement myElement;

        public Context(@Nonnull String featureName, @Nonnull RsElement element) {
            myFeatureName = featureName;
            myElement = element;
        }

        @Nonnull
        public String getFeatureName() {
            return myFeatureName;
        }

        @Nonnull
        public RsElement getElement() {
            return myElement;
        }
    }

    @Override
    public LocalizeValue getText(Context ctx) {
        return LocalizeValue.of(RsBundle.message(
            Boolean.TRUE.equals(isCargoFeatureEnabled(ctx.getElement(), ctx.getFeatureName()))
                ? "intention.Rust.ToggleFeatureIntention.disable"
                : "intention.Rust.ToggleFeatureIntention.enable",
            ctx.getFeatureName()
        ));
    }

    @Nullable
    @Override
    public Context findApplicableContext(@Nonnull Project project, @Nonnull Editor editor, @Nonnull PsiElement element) {
        List<PsiElement> expandedElementsOrSelf = RsExpandedElementUtil.findExpansionElements(element);
        if (expandedElementsOrSelf == null) {
            expandedElementsOrSelf = Collections.singletonList(element);
        }

        RsMetaItem featureMetaItem = null;
        for (PsiElement expanded : expandedElementsOrSelf) {
            RsMetaItem metaItem = PsiElementExt.ancestorOrSelf(expanded, RsMetaItem.class);
            while (metaItem != null) {
                if ("feature".equals(metaItem.getName())) {
                    PsiElement ancestor = metaItem.getParent();
                    while (ancestor != null) {
                        if (RsPsiPattern.anyCfgCondition.accepts(ancestor)) {
                            featureMetaItem = metaItem;
                            break;
                        }
                        ancestor = ancestor.getParent();
                    }
                    if (featureMetaItem != null) break;
                }
                metaItem = PsiElementExt.ancestorStrict(metaItem, RsMetaItem.class);
            }
            if (featureMetaItem != null) break;
        }
        if (featureMetaItem == null) return null;

        RsElement context = (RsElement) featureMetaItem.getLitExpr();
        if (context == null) return null;
        String featureName = org.rust.lang.core.psi.ext.impl.RsLitExprUtil.getStringValue(featureMetaItem.getLitExpr());
        if (featureName == null) return null;
        if (isCargoFeatureEnabled(context, featureName) == null) return null;

        return new Context(featureName, context);
    }

    @Override
    public boolean startInWriteAction() {
        return false;
    }

    @Override
    public void invoke(@Nonnull Project project, @Nonnull Editor editor, @Nonnull Context ctx) {
        RsElement el = ctx.getElement();
        org.rust.cargo.api.model.CargoProject cargoProject = RsElementExtUtil.getCargoProject(el);
        if (cargoProject == null) return;
        CargoWorkspace.Package pkg = RsElementUtil.getContainingCargoPackage(el);
        if (pkg == null) return;

        PackageFeature feature = null;
        for (PackageFeature f : pkg.getFeatures()) {
            if (f.getName().equals(ctx.getFeatureName())) {
                feature = f;
                break;
            }
        }
        if (feature == null) return;
        Map<String, FeatureState> featureState = pkg.getFeatureState();
        FeatureState state = featureState.get(ctx.getFeatureName());
        if (state == null) return;
        CargoProjectsUtil.getCargoProjects(project).modifyFeatures(
            cargoProject,
            Collections.singleton(feature),
            state.not()
        );
    }

    // No intention preview because it doesn't modify any code
    @Nonnull
    @Override
    protected IntentionPreviewInfo generatePreview(@Nonnull IntentionContext previewContext) {
        return IntentionPreviewInfo.EMPTY;
    }

    @Nullable
    private Boolean isCargoFeatureEnabled(@Nonnull RsElement element, @Nonnull String name) {
        CargoWorkspace.Package pkg = RsElementUtil.getContainingCargoPackage(element);
        if (pkg == null) return null;
        if (pkg.getOrigin() != PackageOrigin.WORKSPACE) return null;

        Map<String, FeatureState> featureState = pkg.getFeatureState();
        FeatureState state = featureState.get(name);
        if (state == null) return null;
        return state.isEnabled();
    }
}
