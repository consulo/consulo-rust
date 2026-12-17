/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */
package org.rust.ide.actions;

import consulo.annotation.component.ActionImpl;
import consulo.annotation.component.ActionParentRef;
import consulo.annotation.component.ActionRef;
import consulo.annotation.component.ActionRefAnchor;
import consulo.codeEditor.Editor;
import consulo.document.Document;
import consulo.document.FileDocumentManager;
import consulo.language.editor.CommonDataKeys;
import consulo.localize.LocalizeValue;
import consulo.platform.base.icon.PlatformIconGroup;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import consulo.ui.ex.action.AnActionEvent;
import consulo.ui.ex.action.LegacyDumbAwareAction;
import consulo.virtualFileSystem.VirtualFile;
import org.rust.cargo.api.model.CargoProject;
import org.rust.cargo.project.model.CargoProjectLocator;
import org.rust.cargo.project.model.CargoProjectServiceUtil;
import org.rust.cargo.toolchain.RsToolchainLocator;
import org.rust.cargo.toolchain.tools.Rustup;
import org.rust.ide.rustfmt.Rustfmt;
import org.rust.lang.core.psi.impl.RsFile;
import org.rust.openapiext.OpenApiUtil;

@ActionImpl(
    id = "Cargo.RustfmtFile",
    parents = @ActionParentRef(
        value = @ActionRef(id = "CodeMenu"),
        anchor = ActionRefAnchor.LAST
    )
)
public class RustfmtFileAction extends LegacyDumbAwareAction {
    public RustfmtFileAction() {
        getTemplatePresentation().setText(RustLocalize.actionCargoRustfmtfileText());
        getTemplatePresentation().setDescription(RustLocalize.actionCargoRustfmtfileDescription());
        getTemplatePresentation().setIcon(PlatformIconGroup.actionsIntentionbulb());
    }

    @Override
    public void update(AnActionEvent e) {
        super.update(e);
        e.getPresentation().setEnabled(getContext(e) != null);
    }

    @Override
    public void actionPerformed(AnActionEvent e) {
        Context ctx = getContext(e);
        if (ctx == null) return;
        OpenApiUtil.checkWriteAccessNotAllowed();
        String formattedText = OpenApiUtil.computeWithCancelableProgress(
            ctx.cargoProject.getProject(),
            RustLocalize.actionCargoRustfmtfileProgressDefaultText(),
            () -> reformatDocumentAndGetText(ctx.cargoProject, ctx.rustfmt, ctx.document)
        );
        if (formattedText == null) return;
        VirtualFile file = FileDocumentManager.getInstance().getFile(ctx.document);
        String fileName = file != null ? file.getPresentableName() : null;
        LocalizeValue commandName = fileName != null
            ? RustLocalize.actionCargoRustfmtfileFileText(fileName)
            : RustLocalize.actionCargoRustfmtfileDefaultText();
        OpenApiUtil.runWriteCommandAction(ctx.cargoProject.getProject(), commandName, () -> ctx.document.setText(formattedText));
    }

    private String reformatDocumentAndGetText(CargoProject cargoProject, Rustfmt rustfmt, Document document) {
        if (Rustup.checkNeedInstallRustfmt(cargoProject.getProject(), CargoProjectLocator.getWorkingDirectory(cargoProject))) return null;
        return rustfmt.reformatDocumentTextOrNull(cargoProject, document);
    }

    private Context getContext(AnActionEvent e) {
        Project project = e.getData(consulo.project.Project.KEY);
        if (project == null) return null;
        var toolchain = RsToolchainLocator.getToolchain(project);
        if (toolchain == null) return null;
        Rustfmt rustfmt = Rustfmt.rustfmt(toolchain);
        if (rustfmt == null) return null;
        Editor editor = e.getData(CommonDataKeys.EDITOR);
        if (editor == null) return null;
        Document document = editor.getDocument();
        VirtualFile file = OpenApiUtil.getVirtualFile(document);
        if (file == null) return null;
        // a file of a remote platform is formatted by the rustfmt of that platform
        if (!(file.isInLocalLikeFileSystem() && RsFile.isRustFile(file))) return null;
        CargoProject cargoProject = CargoProjectServiceUtil.getCargoProjects(project).findProjectForFile(file);
        if (cargoProject == null) return null;
        return new Context(cargoProject, rustfmt, document);
    }

    private record Context(CargoProject cargoProject, Rustfmt rustfmt, Document document) {}
}
