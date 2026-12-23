/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.ide.refactoring.suggested;

import consulo.language.editor.refactoring.suggested.SuggestedRefactoringSupport;

public record RsSignatureAdditionalData(boolean isFunction) implements SuggestedRefactoringSupport.SignatureAdditionalData {
}
