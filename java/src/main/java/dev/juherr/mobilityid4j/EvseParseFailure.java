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

import java.util.Arrays;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Why a string is not an EVSE id, mirroring the TypeScript reference: each diagnosis returns
 * {@code null} when the string parses, otherwise a message and the reason of the format the input
 * looks like.
 */
record EvseParseFailure(String message, ParseFailureReason reason) {
    private static final Pattern ISO_COUNTRY_AND_OPERATOR = Pattern.compile("[A-Za-z]{2}[A-Za-z0-9]{3}");
    private static final Pattern ISO_OPERATOR_AND_ID_TYPE = Pattern.compile("[A-Za-z0-9]{3}[Ee]");
    private static final Pattern DIN_COUNTRY_AND_OPERATOR = Pattern.compile("\\+?[0-9]{4,}");
    private static final Pattern DIN_OVERLONG_OPERATOR = Pattern.compile("[0-9]{7,}");
    private static final Pattern LEADING_LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern LEADING_DIN = Pattern.compile("[+0-9]");

    ValidationException toException() {
        return new ValidationException(message, reason);
    }

    static @Nullable EvseParseFailure iso(String raw) {
        var matcher = EvseIdIso.FULL.matcher(raw);
        if (!matcher.matches()) {
            return new EvseParseFailure("Invalid ISO EVSE ID: " + raw, isoReason(raw));
        }
        // The full pattern accepts any two letters: only the ISO 3166-1 table can still refuse it.
        try {
            CountryCode.of(matcher.group(1));
            return null;
        } catch (ValidationException e) {
            return new EvseParseFailure(String.valueOf(e.getMessage()), e.reason());
        }
    }

    static @Nullable EvseParseFailure din(String raw) {
        if (EvseIdDin.FULL.matcher(raw).matches()) {
            return null;
        }
        return new EvseParseFailure("Invalid DIN EVSE ID: " + raw, dinReason(raw));
    }

    // ISO is tried first, then DIN. A leading letter means ISO, a leading '+' or digit DIN.
    static @Nullable EvseParseFailure any(String raw) {
        var iso = iso(raw);
        if (iso == null) {
            return null;
        }
        var din = din(raw);
        if (din == null) {
            return null;
        }
        ParseFailureReason reason;
        if (LEADING_LETTER.matcher(raw).lookingAt()) {
            reason = iso.reason();
        } else if (LEADING_DIN.matcher(raw).lookingAt()) {
            reason = din.reason();
        } else {
            reason = ParseFailureReason.FORMAT;
        }
        return new EvseParseFailure(
                "Invalid EVSE ID: " + raw + " (ISO: " + iso.message() + "; DIN: " + din.message() + ")", reason);
    }

    // Only the starred form country*operator*Eoutlet splits reliably; compact or mixed forms are format.
    private static ParseFailureReason isoReason(String raw) {
        var parts = raw.split("\\*", -1);
        if (parts.length < 3) {
            return ParseFailureReason.FORMAT;
        }
        var country = parts[0];
        var operator = parts[1];
        if (ISO_COUNTRY_AND_OPERATOR.matcher(country).lookingAt()) {
            return ParseFailureReason.FORMAT;
        }
        if (operator.length() > 3 && ISO_OPERATOR_AND_ID_TYPE.matcher(operator).lookingAt()) {
            return ParseFailureReason.FORMAT;
        }
        if (CountryCode.parse(country) == null) {
            return ParseFailureReason.COUNTRY_CODE;
        }
        if (OperatorIdIso.parse(operator) == null) {
            return ParseFailureReason.OPERATOR_ID;
        }
        var typedOutlet = rest(parts);
        if (!typedOutlet.startsWith("E") && !typedOutlet.startsWith("e")) {
            return ParseFailureReason.ID_TYPE;
        }
        if (!EvseIdIso.POWER_OUTLET.matcher(typedOutlet.substring(1)).matches()) {
            return ParseFailureReason.POWER_OUTLET_ID;
        }
        return ParseFailureReason.FORMAT;
    }

    // DIN separators are mandatory: a digit run too long for its segment may be a missing separator.
    private static ParseFailureReason dinReason(String raw) {
        var parts = raw.split("\\*", -1);
        if (parts.length < 3) {
            return ParseFailureReason.FORMAT;
        }
        if (DIN_COUNTRY_AND_OPERATOR.matcher(parts[0]).matches()
                || DIN_OVERLONG_OPERATOR.matcher(parts[1]).matches()) {
            return ParseFailureReason.FORMAT;
        }
        return EvseIdDin.validate(parts[0], parts[1], rest(parts))
                .map(EvseValidationError::reason)
                .orElse(ParseFailureReason.FORMAT);
    }

    private static String rest(String[] parts) {
        return String.join("*", Arrays.asList(parts).subList(2, parts.length));
    }
}
