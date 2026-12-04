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
import org.jspecify.annotations.Nullable;

/** Common EVSE identifier contract across supported formats. */
public sealed interface EvseId permits EvseIdIso, EvseIdDin {
    /**
     * Returns the outlet-specific part of the EVSE identifier.
     *
     * @return power outlet identifier fragment
     */
    String powerOutletId();

    /**
     * Creates an EVSE ID from individual parts, selecting ISO or DIN based on validation.
     *
     * @param countryCode country code part
     * @param operatorId operator code part
     * @param powerOutletId outlet part
     * @return validated EVSE ID
     */
    static EvseId of(String countryCode, String operatorId, String powerOutletId) {
        var isoError = EvseIdIso.validate(countryCode, operatorId, powerOutletId);
        var dinError = EvseIdDin.validate(countryCode, operatorId, powerOutletId);

        if (isoError.isEmpty()) {
            return EvseIdIso.of(countryCode, operatorId, powerOutletId);
        }
        if (dinError.isEmpty()) {
            return EvseIdDin.of(countryCode, operatorId, powerOutletId);
        }

        var e1 = isoError.orElseThrow();
        var e2 = dinError.orElseThrow();
        var error = e1.priority() >= e2.priority() ? e1 : e2;
        throw new ValidationException(error.description(), error.reason());
    }

    /**
     * Parses an EVSE ID string in either ISO or DIN form.
     *
     * @param evseId raw EVSE ID
     * @return parsed EVSE ID, or {@code null} when invalid
     */
    static @Nullable EvseId parse(@Nullable String evseId) {
        if (evseId == null) {
            return null;
        }
        var iso = EvseIdIso.parse(evseId);
        if (iso != null) {
            return iso;
        }
        return EvseIdDin.parse(evseId);
    }

    /**
     * Parses an EVSE ID string in either ISO or DIN form, ISO first.
     *
     * @param evseId raw EVSE ID
     * @return parsed EVSE ID
     * @throws ValidationException naming both the ISO and the DIN failure, with the reason of the
     *     format the input looks like: ISO for a leading letter, DIN for a leading {@code +} or
     *     digit, {@link ParseFailureReason#FORMAT} otherwise
     */
    static EvseId parseStrict(String evseId) {
        var parsed = parse(evseId);
        if (parsed != null) {
            return parsed;
        }
        var failure = Objects.requireNonNull(EvseParseFailure.any(evseId));
        throw new ValidationException(failure.message(), failure.reason());
    }

    /**
     * Parses an EVSE ID string in either ISO or DIN form, reporting why it is invalid instead of
     * throwing.
     *
     * @param evseId raw EVSE ID
     * @return the EVSE ID, or the failure {@link #parseStrict(String)} would throw
     */
    static ParseResult<EvseId> tryParse(@Nullable String evseId) {
        return ParseAttempt.attempt(evseId, EvseId::parseStrict);
    }
}
