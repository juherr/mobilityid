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
package dev.juherr.mobilityid4j.interpolators;

import dev.juherr.mobilityid4j.ContractId;
import dev.juherr.mobilityid4j.ContractIdStandard;
import dev.juherr.mobilityid4j.CountryCode;
import dev.juherr.mobilityid4j.EvseId;
import dev.juherr.mobilityid4j.EvseIdDin;
import dev.juherr.mobilityid4j.EvseIdIso;
import dev.juherr.mobilityid4j.OperatorIdDin;
import dev.juherr.mobilityid4j.OperatorIdIso;
import dev.juherr.mobilityid4j.ParseResult;
import dev.juherr.mobilityid4j.PartyId;
import dev.juherr.mobilityid4j.PhoneCountryCode;
import dev.juherr.mobilityid4j.ProviderId;
import org.jspecify.annotations.Nullable;

/** Convenience parser entry points for mobility ID domain types. */
public final class MobilityIdParsers {
    private MobilityIdParsers() {}

    /**
     * Parses an ISO contract ID.
     *
     * @param raw raw contract ID string
     * @return parsed contract ID, or {@code null} when invalid
     */
    public static @Nullable ContractId parseContractIdIso(@Nullable String raw) {
        return ContractId.parse(ContractIdStandard.ISO, raw);
    }

    /**
     * Parses a DIN contract ID.
     *
     * @param raw raw contract ID string
     * @return parsed contract ID, or {@code null} when invalid
     */
    public static @Nullable ContractId parseContractIdDin(@Nullable String raw) {
        return ContractId.parse(ContractIdStandard.DIN, raw);
    }

    /**
     * Parses an EMI3 contract ID.
     *
     * @param raw raw contract ID string
     * @return parsed contract ID, or {@code null} when invalid
     */
    public static @Nullable ContractId parseContractIdEmi3(@Nullable String raw) {
        return ContractId.parse(ContractIdStandard.EMI3, raw);
    }

    /**
     * Parses an EVSE ID in ISO or DIN format.
     *
     * @param raw raw EVSE ID
     * @return parsed EVSE ID, or {@code null} when invalid
     */
    public static @Nullable EvseId parseEvseId(@Nullable String raw) {
        return EvseId.parse(raw);
    }

    /**
     * Parses an ISO EVSE ID.
     *
     * @param raw raw EVSE ID
     * @return parsed ISO EVSE ID, or {@code null} when invalid
     */
    public static @Nullable EvseIdIso parseEvseIdIso(@Nullable String raw) {
        return EvseIdIso.parse(raw);
    }

    /**
     * Parses a DIN EVSE ID.
     *
     * @param raw raw EVSE ID
     * @return parsed DIN EVSE ID, or {@code null} when invalid
     */
    public static @Nullable EvseIdDin parseEvseIdDin(@Nullable String raw) {
        return EvseIdDin.parse(raw);
    }

    /**
     * Parses a provider ID.
     *
     * @param raw raw provider ID
     * @return parsed provider ID, or {@code null} when invalid
     */
    public static @Nullable ProviderId parseProviderId(@Nullable String raw) {
        return ProviderId.parse(raw);
    }

    /**
     * Parses a country code.
     *
     * @param raw raw country code
     * @return parsed country code, or {@code null} when invalid
     */
    public static @Nullable CountryCode parseCountryCode(@Nullable String raw) {
        return CountryCode.parse(raw);
    }

    /**
     * Parses a phone country code.
     *
     * @param raw raw phone country code
     * @return parsed phone country code, or {@code null} when invalid
     */
    public static @Nullable PhoneCountryCode parsePhoneCountryCode(@Nullable String raw) {
        return PhoneCountryCode.parse(raw);
    }

    /**
     * Parses an ISO operator ID.
     *
     * @param raw raw operator ID
     * @return parsed operator ID, or {@code null} when invalid
     */
    public static @Nullable OperatorIdIso parseOperatorIdIso(@Nullable String raw) {
        return OperatorIdIso.parse(raw);
    }

    /**
     * Parses a DIN operator ID.
     *
     * @param raw raw operator ID
     * @return parsed operator ID, or {@code null} when invalid
     */
    public static @Nullable OperatorIdDin parseOperatorIdDin(@Nullable String raw) {
        return OperatorIdDin.parse(raw);
    }

    /**
     * Parses a party ID.
     *
     * @param raw raw party ID
     * @return parsed party ID, or {@code null} when invalid
     */
    public static @Nullable PartyId parsePartyId(@Nullable String raw) {
        return PartyId.parse(raw);
    }

    /**
     * Parses a country code, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<CountryCode> tryParseCountryCode(@Nullable String raw) {
        return CountryCode.tryParse(raw);
    }

    /**
     * Parses a phone country code, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<PhoneCountryCode> tryParsePhoneCountryCode(@Nullable String raw) {
        return PhoneCountryCode.tryParse(raw);
    }

    /**
     * Parses a provider ID, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<ProviderId> tryParseProviderId(@Nullable String raw) {
        return ProviderId.tryParse(raw);
    }

    /**
     * Parses an ISO operator ID, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<OperatorIdIso> tryParseOperatorIdIso(@Nullable String raw) {
        return OperatorIdIso.tryParse(raw);
    }

    /**
     * Parses a DIN operator ID, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<OperatorIdDin> tryParseOperatorIdDin(@Nullable String raw) {
        return OperatorIdDin.tryParse(raw);
    }

    /**
     * Parses a party ID, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<PartyId> tryParsePartyId(@Nullable String raw) {
        return PartyId.tryParse(raw);
    }

    /**
     * Parses an ISO contract ID, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<ContractId> tryParseContractIdIso(@Nullable String raw) {
        return ContractId.tryParse(ContractIdStandard.ISO, raw);
    }

    /**
     * Parses a DIN contract ID, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<ContractId> tryParseContractIdDin(@Nullable String raw) {
        return ContractId.tryParse(ContractIdStandard.DIN, raw);
    }

    /**
     * Parses an EMI3 contract ID, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<ContractId> tryParseContractIdEmi3(@Nullable String raw) {
        return ContractId.tryParse(ContractIdStandard.EMI3, raw);
    }

    /**
     * Parses an EVSE ID in ISO or DIN format, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<EvseId> tryParseEvseId(@Nullable String raw) {
        return EvseId.tryParse(raw);
    }

    /**
     * Parses an ISO EVSE ID, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<EvseIdIso> tryParseEvseIdIso(@Nullable String raw) {
        return EvseIdIso.tryParse(raw);
    }

    /**
     * Parses a DIN EVSE ID, reporting why it is invalid instead of throwing.
     *
     * @param raw raw value
     * @return the parsed value, or the failure with its message and reason
     */
    public static ParseResult<EvseIdDin> tryParseEvseIdDin(@Nullable String raw) {
        return EvseIdDin.tryParse(raw);
    }
}
