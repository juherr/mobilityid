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

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * EVSE identifier in DIN format.
 *
 * @param countryCode phone country code with leading {@code +}
 * @param operatorId DIN operator identifier
 * @param powerOutletId outlet identifier fragment
 */
public record EvseIdDin(PhoneCountryCode countryCode, OperatorIdDin operatorId, String powerOutletId)
        implements EvseId {
    private static final Pattern POWER_OUTLET = Pattern.compile("[0-9*]{1,32}");
    static final Pattern FULL = Pattern.compile("^(\\+?[0-9]{1,3})\\*([0-9]{3,6})\\*([0-9*]{1,32})$");

    /**
     * Creates and validates a DIN EVSE identifier.
     */
    public EvseIdDin {
        var normalizedPower = Ascii.toUpperCase(powerOutletId);
        if (!POWER_OUTLET.matcher(normalizedPower).matches()) {
            throw new ValidationException("Invalid powerOutletId for DIN format", ParseFailureReason.POWER_OUTLET_ID);
        }
        powerOutletId = normalizedPower;
    }

    /**
     * Creates a DIN EVSE identifier from parts.
     *
     * @param countryCode phone country code
     * @param operatorId DIN operator identifier
     * @param powerOutletId outlet identifier fragment
     * @return validated DIN EVSE identifier
     */
    public static EvseIdDin of(String countryCode, String operatorId, String powerOutletId) {
        var error = validate(countryCode, operatorId, powerOutletId);
        if (error.isPresent()) {
            var failure = error.orElseThrow();
            throw new ValidationException(failure.description(), failure.reason());
        }
        return new EvseIdDin(
                PhoneCountryCode.of(countryCode), OperatorIdDin.of(operatorId), Ascii.toUpperCase(powerOutletId));
    }

    /**
     * Parses a DIN EVSE identifier.
     *
     * @param evseId raw EVSE ID
     * @return parsed DIN EVSE ID, or {@code null} when invalid
     */
    public static @Nullable EvseIdDin parse(@Nullable String evseId) {
        if (evseId == null) {
            return null;
        }
        var matcher = FULL.matcher(evseId);
        if (!matcher.matches()) {
            return null;
        }
        try {
            return of(matcher.group(1), matcher.group(2), matcher.group(3));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Parses a DIN EVSE identifier.
     *
     * @param evseId raw EVSE ID
     * @return parsed DIN EVSE ID
     * @throws ValidationException with the reason of the failing component when the starred form
     *     tells it apart, {@link ParseFailureReason#FORMAT} otherwise
     */
    public static EvseIdDin parseStrict(String evseId) {
        var parsed = parse(evseId);
        if (parsed != null) {
            return parsed;
        }
        var failure = Objects.requireNonNull(EvseParseFailure.din(evseId));
        throw new ValidationException(failure.message(), failure.reason());
    }

    /**
     * Parses a DIN EVSE identifier, reporting why it is invalid instead of throwing.
     *
     * @param evseId raw EVSE ID
     * @return the DIN EVSE ID, or the failure {@link #parseStrict(String)} would throw
     */
    public static ParseResult<EvseIdDin> tryParse(@Nullable String evseId) {
        return ParseAttempt.attempt(evseId, EvseIdDin::parseStrict);
    }

    static Optional<EvseValidationError> validate(String countryCode, String operatorId, String powerOutletId) {
        if (countryCode == null || operatorId == null || powerOutletId == null) {
            return Optional.of(new EvseValidationError(
                    1, "Invalid countryCode for ISO or DIN format", ParseFailureReason.PHONE_COUNTRY_CODE));
        }
        var cc = Ascii.toUpperCase(countryCode);
        var op = Ascii.toUpperCase(operatorId);
        var po = Ascii.toUpperCase(powerOutletId);

        if (PhoneCountryCode.parse(cc) == null) {
            return Optional.of(new EvseValidationError(
                    1, "Invalid countryCode for ISO or DIN format", ParseFailureReason.PHONE_COUNTRY_CODE));
        }
        if (OperatorIdDin.parse(op) == null) {
            return Optional.of(
                    new EvseValidationError(2, "Invalid operatorId for DIN format", ParseFailureReason.OPERATOR_ID));
        }
        if (!POWER_OUTLET.matcher(po).matches()) {
            return Optional.of(new EvseValidationError(
                    3, "Invalid powerOutletId for DIN format", ParseFailureReason.POWER_OUTLET_ID));
        }
        return Optional.empty();
    }

    @Override
    public String toString() {
        return countryCode + "*" + operatorId + "*" + powerOutletId;
    }
}
