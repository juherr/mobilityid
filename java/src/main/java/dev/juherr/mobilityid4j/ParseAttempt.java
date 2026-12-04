/*
 * Copyright (c) 2014 The New Motion team, and respective contributors
 * Copyright (c) 2026 Julien Herr, and respective contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.juherr.mobilityid4j;

import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/** Runs a strict parser and turns its {@link ValidationException} into a {@link ParseResult}. */
final class ParseAttempt {
    static final String NULL_INPUT = "Input must not be null";

    private ParseAttempt() {}

    // Any other exception is a bug rather than an invalid input, and keeps propagating.
    static <T> ParseResult<T> attempt(@Nullable String raw, Function<String, T> strict) {
        if (raw == null) {
            return new ParseResult.Failure<>(NULL_INPUT, ParseFailureReason.FORMAT);
        }
        try {
            return new ParseResult.Success<>(strict.apply(raw));
        } catch (ValidationException e) {
            return new ParseResult.Failure<>(String.valueOf(e.getMessage()), e.reason());
        }
    }
}
