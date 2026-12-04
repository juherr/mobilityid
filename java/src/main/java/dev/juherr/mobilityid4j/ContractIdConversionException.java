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
 * Thrown by {@link ContractId#convertTo(ContractIdStandard)} when the contract id cannot be
 * expressed in the requested standard. It extends {@link IllegalStateException}, so existing
 * callers keep working; {@link #reason()} is always {@link ParseFailureReason#UNCONVERTIBLE}.
 */
public final class ContractIdConversionException extends IllegalStateException {
    private static final long serialVersionUID = 1L;

    ContractIdConversionException(String message) {
        super(message);
    }

    /**
     * Returns the machine-readable reason of the failure.
     *
     * @return {@link ParseFailureReason#UNCONVERTIBLE}
     */
    public ParseFailureReason reason() {
        return ParseFailureReason.UNCONVERTIBLE;
    }
}
