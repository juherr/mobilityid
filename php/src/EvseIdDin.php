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

use Juherr\MobilityId\EvseIdStandard\Din;

final readonly class EvseIdDin extends AbstractEvseId implements Din
{
    private function __construct(
        PhoneCountryCode $countryCode,
        OperatorIdDin $operatorId,
        string $powerOutletId
    ) {
        parent::__construct($countryCode, $operatorId, $powerOutletId);
    }

    public static function of(string $evseIdString): self
    {
        $regex = EvseIdParser::getDinEvseIdRegex();
        if (preg_match($regex, $evseIdString, $matches) === 1) {
            $countryCode = PhoneCountryCode::of($matches[1]);
            $operatorId = OperatorIdDin::of($matches[2]);
            $powerOutletId = $matches[3];

            return new self($countryCode, $operatorId, $powerOutletId);
        }

        throw new ValidationException(
            "'{$evseIdString}' is not a valid DIN EVSE ID",
            self::diagnose($evseIdString)
        );
    }

    public static function ofParts(
        CountryCode|PhoneCountryCode $countryCode,
        OperatorIdDin $operatorId,
        string $powerOutletId
    ): self {
        // Scala EvseIdDin.create does: val ccWithPlus = if (cc.startsWith("+")) cc else s"+$cc"
        // PhoneCountryCode::of already handles the + sign. So we can just pass the countryCode.
        // The PhoneCountryCode needs to be built from the countryCode string to ensure proper validation.

        if (! $countryCode instanceof PhoneCountryCode) {
            throw new ValidationException(
                'Country code must be of type PhoneCountryCode for DIN EVSE ID',
                ParseFailureReason::PhoneCountryCode
            );
        }

        $regex = '/^' . EvseIdParser::getDinPowerOutletIdRegex() . '$/D'; // Need to validate the powerOutletId separately
        if (preg_match($regex, $powerOutletId) !== 1) {
            throw new ValidationException(
                "'{$powerOutletId}' is not a valid DIN Power Outlet ID",
                ParseFailureReason::PowerOutletId
            );
        }

        return new self($countryCode, $operatorId, $powerOutletId);
    }

    public static function opt(string $evseIdString): ?self
    {
        try {
            return self::of($evseIdString);
        } catch (\InvalidArgumentException) {
            return null;
        }
    }

    /**
     * Names the failing segment of a DIN EVSE id, whose separators are mandatory. A digit run too
     * long for its segment may be a missing separator (`+49810*000*1`), so it is `Format`.
     */
    private static function diagnose(string $evseIdString): ParseFailureReason
    {
        $segments = explode(self::SEPARATOR, $evseIdString);
        if (\count($segments) < 3) {
            return ParseFailureReason::Format;
        }
        [$country, $operator] = $segments;
        if (preg_match('/^\+?[0-9]{4,}$/D', $country) === 1 || preg_match('/^[0-9]{7,}$/D', $operator) === 1) {
            return ParseFailureReason::Format;
        }
        if (! PhoneCountryCode::isValid($country)) {
            return ParseFailureReason::PhoneCountryCode;
        }
        if (! OperatorIdDin::isValid($operator)) {
            return ParseFailureReason::OperatorId;
        }

        // The pattern matches whenever every segment is valid, so the power outlet id is the
        // only part left to blame.
        return ParseFailureReason::PowerOutletId;
    }
}
