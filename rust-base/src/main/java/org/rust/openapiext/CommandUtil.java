/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */
package org.rust.openapiext;

import consulo.annotation.access.RequiredWriteAction;
import consulo.language.psi.PsiFile;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import jakarta.annotation.Nonnull;

import java.util.function.Supplier;

/**
 * Bridge class delegating to {@link OpenApiUtil}.
 */
public final class CommandUtil {
    private CommandUtil() {
    }

    public static <T> T runWriteCommandAction(@Nonnull Project project,
                                               @Nonnull LocalizeValue commandName,
                                               @Nonnull PsiFile[] files,
                                               @Nonnull @RequiredWriteAction Supplier<T> command) {
        return OpenApiUtil.runWriteCommandAction(project, commandName, files, command);
    }

    public static void runWriteCommandAction(@Nonnull Project project,
                                              @Nonnull LocalizeValue commandName,
                                              @Nonnull @RequiredWriteAction Runnable command) {
        OpenApiUtil.runWriteCommandAction(project, commandName, new PsiFile[0], () -> { command.run(); return null; });
    }

    public static void runWriteCommandAction(@Nonnull Project project,
                                              @Nonnull LocalizeValue commandName,
                                              @Nonnull PsiFile file,
                                              @Nonnull @RequiredWriteAction Runnable command) {
        OpenApiUtil.runWriteCommandAction(project, commandName, new PsiFile[]{file}, () -> { command.run(); return null; });
    }

    public static void runUndoTransparentWriteCommandAction(@Nonnull Project project, @Nonnull @RequiredWriteAction Runnable command) {
        OpenApiUtil.runUndoTransparentWriteCommandAction(project, command);
    }

    public static void checkWriteAccessNotAllowed() {
        OpenApiUtil.checkWriteAccessNotAllowed();
    }
}
