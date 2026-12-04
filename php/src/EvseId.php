<?php

declare(strict_types=1);

/*
 * This file is part of the Mobility ID library.
 *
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

namespace Juherr\MobilityId;

final class EvseId
{
    private function __construct() {} // Prevent instantiation

    /**
     * Attempts to parse an EVSE ID string, trying ISO format first, then DIN format.
     *
     * @param string $evseIdString the EVSE ID string to parse
     *
     * @return AbstractEvseId the parsed EVSE ID
     *
     * @throws ValidationException if the string is not a valid ISO or DIN EVSE ID; its reason is the
     *                             ISO one when the string starts with a letter, the DIN one when it
     *                             starts with `+` or a digit, `Format` otherwise
     */
    public static function of(string $evseIdString): AbstractEvseId
    {
        // Try ISO first
        try {
            return EvseIdIso::of($evseIdString);
        } catch (ValidationException $eIso) {
            // If ISO fails, try DIN
            try {
                return EvseIdDin::of($evseIdString);
            } catch (ValidationException $eDin) {
                // Neither format is implied, so the message carries both; the reason is the one of
                // the format the input looks like.
                $reason = match (true) {
                    preg_match('/^[A-Za-z]/', $evseIdString) === 1 => $eIso->reason,
                    preg_match('/^[+0-9]/', $evseIdString) === 1 => $eDin->reason,
                    default => ParseFailureReason::Format,
                };

                throw new ValidationException("'{$evseIdString}' is not a valid ISO EVSE ID ({$eIso->getMessage()}) "
                . "and not a valid DIN EVSE ID ({$eDin->getMessage()})", $reason, $eIso);
            }
        }
    }

    /**
     * Attempts to parse an EVSE ID string, trying ISO format first, then DIN format.
     * Returns null if parsing fails.
     *
     * @param string $evseIdString the EVSE ID string to parse
     *
     * @return null|AbstractEvseId the parsed EVSE ID, or null if invalid
     */
    public static function opt(string $evseIdString): ?AbstractEvseId
    {
        try {
            return self::of($evseIdString);
        } catch (\InvalidArgumentException) {
            return null;
        }
    }

    /**
     * Creates an EVSE ID from its components, trying to determine the correct format (ISO or DIN).
     *
     * @param string $countryCodeString   Country Code string (e.g., "NL" or "+31").
     * @param string $operatorIdString    Operator ID string (e.g., "TNM" or "810").
     * @param string $powerOutletIdString power Outlet ID string
     *
     * @return AbstractEvseId the created EVSE ID
     *
     * @throws ValidationException if the combination of parts is not valid for any known EVSE ID format;
     *                             its reason is the one of the format that failed on the later part
     *                             (country, then operator, then power outlet), ISO on a tie
     */
    public static function ofParts(
        string $countryCodeString,
        string $operatorIdString,
        string $powerOutletIdString
    ): AbstractEvseId {
        // Try to create ISO EVSE ID
        try {
            $countryCode = CountryCode::of($countryCodeString);
            $operatorId = OperatorIdIso::of($operatorIdString);

            return EvseIdIso::ofParts($countryCode, $operatorId, $powerOutletIdString);
        } catch (ValidationException $eIso) {
            // If ISO fails, try DIN
            try {
                $countryCode = PhoneCountryCode::of($countryCodeString);
                $operatorId = OperatorIdDin::of($operatorIdString);

                return EvseIdDin::ofParts($countryCode, $operatorId, $powerOutletIdString);
            } catch (ValidationException $eDin) {
                // Both failed: the format that got further (country, then operator, then power
                // outlet) names the reason, ISO on a tie, as in Scala. A country is never valid for
                // both formats (letters for ISO, digits for DIN), so one of them always failed on
                // the country: DIN wins only when ISO stopped there and DIN went past it.
                $dinGotFurther = $eIso->reason === ParseFailureReason::CountryCode
                    && $eDin->reason !== ParseFailureReason::PhoneCountryCode;

                throw new ValidationException("Cannot create EVSE ID from parts. Invalid for ISO ({$eIso->getMessage()}) "
                . "and invalid for DIN ({$eDin->getMessage()})", $dinGotFurther ? $eDin->reason : $eIso->reason, $eIso);
            }
        }
    }
}
