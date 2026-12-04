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
 * Machine-readable reason of a parse or validation failure, stable across releases: count
 * failures or report a broken record on {@link #code()}, show the exception message to humans. A
 * component reason is given only when the failing component can be told apart reliably; anything
 * else is {@link #FORMAT}. Reasons check structure and the standards' tables (ISO 3166-1), never
 * real-world registrations.
 */
public enum ParseFailureReason {
    /** The overall shape is not recognized, or the failing part cannot be told apart. */
    FORMAT("format"),
    /** ISO 3166-1 alpha-2 country code. */
    COUNTRY_CODE("country-code"),
    /** DIN phone country code. */
    PHONE_COUNTRY_CODE("phone-country-code"),
    /** Provider id of a contract id, party code of a party id. */
    PROVIDER_ID("provider-id"),
    /** Operator id of an EVSE id (ISO or DIN). */
    OPERATOR_ID("operator-id"),
    /** ISO EVSE id without the {@code E} id type in front of the power outlet id. */
    ID_TYPE("id-type"),
    /** Power outlet id of an EVSE id. */
    POWER_OUTLET_ID("power-outlet-id"),
    /** Instance value of a contract id. */
    INSTANCE("instance"),
    /** Check digit of a contract id differs from the computed one. */
    CHECK_DIGIT("check-digit"),
    /** A contract id cannot be converted to the requested standard. */
    UNCONVERTIBLE("unconvertible");

    private final String code;

    ParseFailureReason(String code) {
        this.code = code;
    }

    /**
     * Returns the stable code shared by every port of the library ({@code "country-code"}, ...).
     *
     * @return stable reason code
     */
    public String code() {
        return code;
    }
}
