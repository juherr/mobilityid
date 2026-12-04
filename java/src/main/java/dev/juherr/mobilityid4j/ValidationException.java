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

/**
 * Thrown by the strict factories, constructors and parsers when the input is not a valid
 * identifier. It extends {@link IllegalArgumentException}, so existing callers keep working;
 * {@link #reason()} names the failing component.
 */
public final class ValidationException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;

    /** Reason of the failure. */
    private final ParseFailureReason reason;

    ValidationException(String message, ParseFailureReason reason) {
        super(message);
        this.reason = reason;
    }

    /**
     * Returns the machine-readable reason of the failure.
     *
     * @return failure reason
     */
    public ParseFailureReason reason() {
        return reason;
    }
}
