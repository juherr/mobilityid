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

use Juherr\MobilityId\EvseIdStandard\Iso;

final readonly class EvseIdIso extends AbstractEvseId implements Iso
{
    private const string ID_TYPE = 'E'; // From Scala EvseIdIso.IdType

    private function __construct(
        CountryCode $countryCode,
        OperatorIdIso $operatorId,
        string $powerOutletId
    ) {
        parent::__construct($countryCode, $operatorId, $powerOutletId);
    }

    public static function of(string $evseIdString): self
    {
        $regex = EvseIdParser::getIsoEvseIdRegex();
        if (preg_match($regex, $evseIdString, $matches) === 1) {
            $countryCode = CountryCode::of($matches[1]);
            $operatorId = OperatorIdIso::of($matches[2]);
            $powerOutletId = strtoupper($matches[3]);

            return new self($countryCode, $operatorId, $powerOutletId);
        }

        throw new ValidationException(
            "'{$evseIdString}' is not a valid ISO EVSE ID",
            self::diagnose($evseIdString)
        );
    }

    public static function ofParts(
        CountryCode $countryCode,
        OperatorIdIso $operatorId,
        string $powerOutletId
    ): self {
        $normalizedPowerOutletId = strtoupper($powerOutletId);

        // Scala validates the power outlet id as given, ([A-Za-z0-9*]{1,31}); the `E` id type is added
        // by the renderer, so a leading `E` given here belongs to the power outlet id.
        $regex = '/^' . EvseIdParser::getIsoPowerOutletIdRegex() . '$/D';
        if (preg_match($regex, $normalizedPowerOutletId) !== 1) {
            throw new ValidationException(
                "'" . self::ID_TYPE . $normalizedPowerOutletId . "' is not a valid ISO Power Outlet ID",
                ParseFailureReason::PowerOutletId
            );
        }

        return new self($countryCode, $operatorId, $normalizedPowerOutletId);
    }

    public function toString(): string
    {
        return $this->countryCode->cc . self::SEPARATOR . $this->operatorId->id . self::SEPARATOR . self::ID_TYPE . $this->powerOutletId;
    }

    public function toCompactString(): string
    {
        return $this->countryCode->cc . $this->operatorId->id . self::ID_TYPE . str_replace(self::SEPARATOR, '', $this->powerOutletId);
    }

    public function partyId(): PartyId
    {
        return PartyId::of($this->countryCode, $this->operatorId);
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
     * Names the failing segment of an ISO EVSE id the full pattern rejected. Only the starred form
     * `country*operator*Eoutlet` splits reliably; compact or mixed forms are `Format`.
     */
    private static function diagnose(string $evseIdString): ParseFailureReason
    {
        $segments = explode(self::SEPARATOR, $evseIdString);
        if (\count($segments) < 3) {
            return ParseFailureReason::Format;
        }
        [$country, $operator] = $segments;
        // A first segment starting with a country and an operator without separator, or a second
        // one starting with an operator and the id type: the input is compact or mixes the compact
        // and starred forms (a power outlet id may hold separators), so it cannot be split.
        if (preg_match('/^[A-Za-z]{2}[A-Za-z0-9]{3}/', $country) === 1
            || preg_match('/^[A-Za-z0-9]{3}[Ee]/', $operator) === 1) {
            return ParseFailureReason::Format;
        }
        if (! CountryCode::isValid($country)) {
            return ParseFailureReason::CountryCode;
        }
        if (! OperatorIdIso::isValid($operator)) {
            return ParseFailureReason::OperatorId;
        }
        $typedPowerOutletId = implode(self::SEPARATOR, \array_slice($segments, 2));
        if (! str_starts_with(strtoupper($typedPowerOutletId), self::ID_TYPE)) {
            return ParseFailureReason::IdType;
        }

        // The pattern matches whenever every segment is valid, so the power outlet id is the
        // only part left to blame.
        return ParseFailureReason::PowerOutletId;
    }
}
