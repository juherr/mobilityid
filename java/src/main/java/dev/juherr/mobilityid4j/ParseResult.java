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

import org.jspecify.annotations.Nullable;

/**
 * Outcome of a {@code tryParse} call: the parsed value, or the message and reason the strict
 * parser would have thrown as a {@link ValidationException}. The type is sealed, so a {@code
 * switch} over {@link Success} and {@link Failure} needs no {@code default} branch.
 *
 * <p>A {@code null} input gives a {@link Failure} with reason {@link ParseFailureReason#FORMAT} and
 * the message {@code "Input must not be null"}, the counterpart of the {@code null} returned by the
 * tolerant {@code parse} methods.
 *
 * @param <T> type of the parsed value
 */
public sealed interface ParseResult<T> permits ParseResult.Success, ParseResult.Failure {
    /**
     * Collapses this result to the tolerant contract.
     *
     * @return the parsed value, or {@code null} for a failure
     */
    default @Nullable T valueOrNull() {
        return this instanceof Success<T> success ? success.value() : null;
    }

    /**
     * Successful parse.
     *
     * @param value parsed value
     * @param <T> type of the parsed value
     */
    record Success<T>(T value) implements ParseResult<T> {}

    /**
     * Failed parse.
     *
     * @param error human-readable message, the one the strict parser throws; it may be reworded
     * @param reason stable machine-readable reason
     * @param <T> type the parse would have produced
     */
    record Failure<T>(String error, ParseFailureReason reason) implements ParseResult<T> {}
}
