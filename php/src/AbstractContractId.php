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

abstract readonly class AbstractContractId implements \Stringable
{
    protected function __construct(
        public CountryCode $countryCode,
        public ProviderId $providerId,
        public string $instanceValue,
        public string $checkDigit
    ) {}

    public function __toString(): string
    {
        return $this->toString();
    }

    public function toString(): string
    {
        return $this->countryCode->cc . '-' . $this->providerId->id . '-' . $this->instanceValue . '-' . $this->checkDigit;
    }

    public function toCompactString(): string
    {
        return $this->countryCode->cc . $this->providerId->id . $this->instanceValue . $this->checkDigit;
    }

    public function toCompactStringWithoutCheckDigit(): string
    {
        return $this->countryCode->cc . $this->providerId->id . $this->instanceValue;
    }

    public function partyId(): PartyId
    {
        return PartyId::of($this->countryCode, $this->providerId);
    }

    // Conversion methods

    /**
     * Converts to ContractIdDin. Only applicable if the current ContractId is EMI3 or ISO and follows specific formats.
     *
     * @throws ValidationException
     */
    public function convertToDin(): ContractIdDin
    {
        if ($this instanceof ContractIdEmi3) {
            if (! str_starts_with($this->instanceValue, 'C0')) {
                throw new ValidationException(
                    "{$this->toString()} cannot be converted to DIN SPEC 91286 format",
                    ParseFailureReason::Unconvertible
                );
            }
            $dinInstance = substr($this->instanceValue, 2, 6);
            $dinCheck = $this->instanceValue[8];

            return ContractIdDin::ofParts($this->countryCode, $this->providerId, $dinInstance, $dinCheck);
        }
        if ($this instanceof ContractIdIso) {
            if (! str_starts_with($this->instanceValue, '00')) {
                throw new ValidationException(
                    "{$this->toString()} cannot be converted to DIN SPEC 91286 format",
                    ParseFailureReason::Unconvertible
                );
            }
            $dinInstance = substr($this->instanceValue, 2, 6);
            $dinCheck = $this->instanceValue[8];

            return ContractIdDin::ofParts($this->countryCode, $this->providerId, $dinInstance, $dinCheck);
        }

        throw new ValidationException(
            'Conversion from ' . static::class . ' to ContractIdDin is not supported.',
            ParseFailureReason::Unconvertible
        );
    }

    /**
     * Converts to ContractIdEmi3. Only applicable if the current ContractId is DIN, or ISO with an EMI3-shaped instance.
     *
     * @throws ValidationException
     */
    public function convertToEmi3(): ContractIdEmi3
    {
        if ($this instanceof ContractIdDin) {
            return ContractIdEmi3::ofParts($this->countryCode, $this->providerId, 'C0' . $this->instanceValue . $this->checkDigit);
        }
        if ($this instanceof ContractIdIso) {
            // An ISO instance is already 9 uppercase alphanumerics, so a leading C makes it EMI3-shaped.
            if (! str_starts_with($this->instanceValue, 'C')) {
                throw new ValidationException(
                    "{$this->toString()} cannot be converted to EMI3 format",
                    ParseFailureReason::Unconvertible
                );
            }

            // ISO and EMI3 share the ISO check digit over the same payload, so it is kept as is.
            return ContractIdEmi3::ofParts($this->countryCode, $this->providerId, $this->instanceValue, $this->checkDigit);
        }

        throw new ValidationException(
            'Conversion from ' . static::class . ' to ContractIdEmi3 is not supported.',
            ParseFailureReason::Unconvertible
        );
    }

    /**
     * Converts to ContractIdIso. Only applicable if the current ContractId is DIN or EMI3.
     *
     * @throws ValidationException
     */
    public function convertToIso(): ContractIdIso
    {
        if ($this instanceof ContractIdDin) {
            return ContractIdIso::ofParts($this->countryCode, $this->providerId, '00' . $this->instanceValue . $this->checkDigit);
        }
        if ($this instanceof ContractIdEmi3) {
            return ContractIdIso::ofParts($this->countryCode, $this->providerId, $this->instanceValue, $this->checkDigit);
        }

        throw new ValidationException(
            'Conversion from ' . static::class . ' to ContractIdIso is not supported.',
            ParseFailureReason::Unconvertible
        );
    }
}
