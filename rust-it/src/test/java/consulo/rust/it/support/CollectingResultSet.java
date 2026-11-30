/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package consulo.rust.it.support;

import consulo.application.util.matcher.PrefixMatcher;
import consulo.language.editor.completion.CompletionResultSet;
import consulo.language.editor.completion.CompletionSorter;
import consulo.language.editor.completion.lookup.LookupElement;
import consulo.language.pattern.ElementPattern;

import java.util.function.Consumer;

/** Hands every variant a provider adds to {@code consumer}, matched against no prefix. */
public final class CollectingResultSet extends CompletionResultSet {
    private final Consumer<LookupElement> myConsumer;

    public CollectingResultSet(Consumer<LookupElement> consumer) {
        super(PrefixMatcher.ALWAYS_TRUE, result -> {
        }, null);
        myConsumer = consumer;
    }

    @Override
    public void addElement(LookupElement element) {
        myConsumer.accept(element);
    }

    @Override
    public CompletionResultSet withPrefixMatcher(PrefixMatcher matcher) {
        return this;
    }

    @Override
    public CompletionResultSet withPrefixMatcher(String prefix) {
        return this;
    }

    @Override
    public CompletionResultSet withRelevanceSorter(CompletionSorter sorter) {
        return this;
    }

    @Override
    public void addLookupAdvertisement(String text) {
    }

    @Override
    public CompletionResultSet caseInsensitive() {
        return this;
    }

    @Override
    public void restartCompletionOnPrefixChange(ElementPattern<String> prefixCondition) {
    }

    @Override
    public void restartCompletionWhenNothingMatches() {
    }
}
