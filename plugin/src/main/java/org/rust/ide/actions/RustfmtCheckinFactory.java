/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */
package org.rust.ide.actions;

import com.intellij.openapi.vcs.changes.ui.BooleanCommitOption;
import consulo.annotation.component.ExtensionImpl;
import consulo.component.ProcessCanceledException;
import consulo.document.Document;
import consulo.document.FileDocumentManager;
import consulo.localize.LocalizeValue;
import consulo.module.extension.ModuleExtensionHelper;
import consulo.platform.base.localize.CommonLocalize;
import consulo.project.Project;
import consulo.rust.localize.RustLocalize;
import consulo.rust.module.extension.RustModuleExtension;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.ui.ex.awt.Messages;
import consulo.ui.ex.awt.UIUtil;
import consulo.versionControlSystem.change.CommitContext;
import consulo.versionControlSystem.change.CommitExecutor;
import consulo.versionControlSystem.checkin.CheckinHandler;
import consulo.versionControlSystem.checkin.CheckinHandler.ReturnResult;
import consulo.versionControlSystem.checkin.CheckinHandlerFactory;
import consulo.versionControlSystem.checkin.CheckinProjectPanel;
import consulo.versionControlSystem.ui.RefreshableOnComponent;
import consulo.virtualFileSystem.VirtualFile;
import jakarta.annotation.Nonnull;
import org.rust.cargo.api.model.CargoProject;
import org.rust.cargo.project.model.CargoProjectLocator;
import org.rust.cargo.project.model.CargoProjectServiceUtil;
import org.rust.cargo.toolchain.RsToolchainLocator;
import org.rust.cargo.toolchain.tools.Rustup;
import org.rust.ide.rustfmt.Rustfmt;
import org.rust.ide.settings.RsVcsConfiguration;
import org.rust.lang.core.psi.impl.RsFile;
import org.rust.openapiext.OpenApiUtil;
import org.rust.stdext.RsResult;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

@ExtensionImpl(id = "rustfmt", order = "after reformat")
public class RustfmtCheckinFactory extends CheckinHandlerFactory {

    @Nonnull
    @Override
    public CheckinHandler createHandler(@Nonnull CheckinProjectPanel panel, @Nonnull CommitContext commitContext) {
        return new CheckinHandler() {
            @Override
            public RefreshableOnComponent getBeforeCheckinConfigurationPanel() {
                if (!ModuleExtensionHelper.getInstance(panel.getProject()).hasModuleExtension(RustModuleExtension.class)) {
                    return null;
                }

                return BooleanCommitOption.create(
                    panel.getProject(),
                    this,
                    false,
                    RustLocalize.runRustfmt().get(),
                    () -> isEnabled(panel),
                    value -> setEnabled(panel, value)
                );
            }

            @Override
            @RequiredUIAccess
            public ReturnResult beforeCheckin(CommitExecutor executor, BiConsumer<Object, Object> additionalDataConsumer) {
                if (!isEnabled(panel)) return ReturnResult.COMMIT;

                FileDocumentManager.getInstance().saveAllDocuments();

                Project project = panel.getProject();
                String[] error = {null};
                String[] errorPath = {null};

                List<FileContext> applicableFiles = new ArrayList<>();
                for (VirtualFile file : panel.getVirtualFiles()) {
                    FileContext ctx = fileContext(file, project);
                    if (ctx != null) applicableFiles.add(ctx);
                }

                for (FileContext ctx : applicableFiles) {
                    VirtualFile file = FileDocumentManager.getInstance().getFile(ctx.document);
                    String path = file != null ? file.getPath() : null;
                    if (Rustup.checkNeedInstallRustfmt(ctx.cargoProject.getProject(), CargoProjectLocator.getWorkingDirectory(ctx.cargoProject))) {
                        error[0] = RustLocalize.rustCheckinFactoryFmtRustfmtNotInstalledMessage().get();
                        errorPath[0] = path;
                        break;
                    }
                    String e;
                    try {
                        RsResult<Void, String> result = execute(ctx.cargoProject, ctx.rustfmt, ctx.document, project);
                        e = result.err();
                    } catch (ProcessCanceledException pce) {
                        return ReturnResult.CANCEL;
                    }

                    if (e != null) {
                        error[0] = e;
                        errorPath[0] = path;
                    }

                    FileDocumentManager.getInstance().saveDocument(ctx.document);
                }

                if (error[0] != null) {
                    return showErrorMessage(panel, executor, error[0], errorPath[0]);
                }

                return ReturnResult.COMMIT;
            }
        };
    }

    private RsResult<Void, String> execute(CargoProject cargoProject, Rustfmt rustfmt, Document document, Project project) {
        VirtualFile file = FileDocumentManager.getInstance().getFile(document);
        String fileName = file != null ? file.getPresentableName() : null;

        var formattedText = OpenApiUtil.computeWithCancelableProgress(
            cargoProject.getProject(),
            fileName != null
                ? RustLocalize.actionCargoRustfmtfileProgressFileText(fileName)
                : RustLocalize.actionCargoRustfmtfileProgressDefaultText(),
            () -> rustfmt.reformatTextDocument(cargoProject, document, project)
        );
        if (formattedText == null) return new RsResult.Err<>(RustLocalize.rustCheckinFactoryFmtFailedMessage().get());

        return formattedText.<Void>map(it -> {
            LocalizeValue commandName = fileName != null
                ? RustLocalize.actionCargoRustfmtfileFileText(fileName)
                : RustLocalize.actionCargoRustfmtfileDefaultText();
            OpenApiUtil.runWriteCommandAction(cargoProject.getProject(), commandName, () -> document.setText(it.getStdout()));
            return null;
        }).mapErr(
            it -> it.getMessage() != null ? it.getMessage() : RustLocalize.rustCheckinFactoryFmtFailedMessage().get()
        );
    }

    @RequiredUIAccess
    private ReturnResult showErrorMessage(CheckinProjectPanel panel, CommitExecutor executor, String errorMsg, String filename) {
        String[] errorLines = errorMsg.split("\n", 2);
        String errorHeader = filename != null
            ? RustLocalize.rustCheckinFactoryFmtHeaderMessage(filename).get() + ":<br/>"
            : "";

        String firstLineError;
        String restOfTheError;
        if (errorLines.length == 2) {
            firstLineError = errorLines[0];
            restOfTheError = errorLines[1];
        } else if (errorLines.length == 0) {
            firstLineError = RustLocalize.rustCheckinFactoryFmtFailedMessage().get();
            restOfTheError = null;
        } else {
            firstLineError = errorLines[0];
            restOfTheError = null;
        }
        String errorDetails = restOfTheError != null
            ? "<br/><br/>" + RustLocalize.details().get() + "<br/>" + restOfTheError
            : "";

        String[] buttons = {commitButtonMessage(executor, panel).get(), CommonLocalize.buttonCancel().get()};
        LocalizeValue question = RustLocalize.rustCheckinFactoryFmtCommitAnywayQuestion();
        LocalizeValue dialogText = RustLocalize.dialogMessageHtmlBodyBrBBBodyHtml(
            errorHeader,
            firstLineError != null ? firstLineError : "",
            question,
            errorDetails
        );
        int answer = Messages.showDialog(
            panel.getProject(),
            dialogText.get(),
            RustLocalize.notificationTitleRustfmt().get(),
            null,
            buttons,
            0,
            1,
            UIUtil.getWarningIcon()
        );
        return switch (answer) {
            case Messages.OK -> ReturnResult.COMMIT;
            case Messages.NO -> ReturnResult.CLOSE_WINDOW;
            default -> ReturnResult.CANCEL;
        };
    }

    private LocalizeValue commitButtonMessage(CommitExecutor executor, CheckinProjectPanel panel) {
        LocalizeValue base = executor != null ? executor.getActionText() : panel.getCommitActionName();
        return base.removeEllipsis();
    }

    private boolean isEnabled(CheckinProjectPanel panel) {
        return RsVcsConfiguration.getInstance(panel.getProject()).getState().getRustFmt();
    }

    private void setEnabled(CheckinProjectPanel panel, boolean enabled) {
        RsVcsConfiguration.getInstance(panel.getProject()).getState().setRustFmt(enabled);
    }

    private FileContext fileContext(VirtualFile file, Project project) {
        var toolchain = RsToolchainLocator.getToolchain(project);
        if (toolchain == null) return null;
        Rustfmt rustfmt = Rustfmt.rustfmt(toolchain);
        if (rustfmt == null) return null;
        Document document = OpenApiUtil.getDocument(file);
        if (document == null) return null;
        if (!RsFile.isRustFile(file)) return null;
        CargoProject cargoProject = CargoProjectServiceUtil.getCargoProjects(project).findProjectForFile(file);
        if (cargoProject == null) return null;
        return new FileContext(cargoProject, rustfmt, document);
    }

    private record FileContext(CargoProject cargoProject, Rustfmt rustfmt, Document document) {}
}
