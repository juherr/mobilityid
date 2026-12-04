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

import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Three-character party code shared by provider, operator and party ids; the caller names the reason. */
final class PartyCode {
    private static final Pattern PATTERN = Pattern.compile("[A-Za-z0-9]{3}");

    private PartyCode() {}

    static String normalize(@Nullable String value, ParseFailureReason reason) {
        if (value == null || !PATTERN.matcher(value).matches()) {
            throw new ValidationException("OperatorId must have a length of 3 and be ASCII letters or digits", reason);
        }
        return Ascii.toUpperCase(value);
    }
}
