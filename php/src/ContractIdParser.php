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

final class ContractIdParser
{
    private const string CHECK_DIGIT_REGEX = '([A-Za-z0-9])';

    private const string ISO_INSTANCE_REGEX = '([A-Za-z0-9]{9})';

    private const string EMI3_INSTANCE_REGEX = '([Cc][A-Za-z0-9]{8})';

    private const string DIN_INSTANCE_REGEX = '([A-Za-z0-9]{6})';

    private function __construct() {} // Prevent instantiation

    /**
     * @internal
     *
     * @throws ValidationException
     */
    public static function assertIsoInstance(string $instanceValue): void
    {
        self::assertInstance($instanceValue, self::ISO_INSTANCE_REGEX, 'ISO 15118-1');
    }

    /**
     * @internal
     *
     * @throws ValidationException
     */
    public static function assertEmi3Instance(string $instanceValue): void
    {
        self::assertInstance($instanceValue, self::EMI3_INSTANCE_REGEX, 'EMI3');
    }

    /**
     * @internal
     *
     * @throws ValidationException
     */
    public static function assertDinInstance(string $instanceValue): void
    {
        self::assertInstance($instanceValue, self::DIN_INSTANCE_REGEX, 'DIN SPEC 91286');
    }

    /**
     * Throws when the separators of `$contractIdString`, an input the full regex of its
     * standard already matched, break `$policy`. A check digit adds a third separator position.
     *
     * @internal
     *
     * @throws ValidationException
     */
    public static function assertSeparatorPolicy(
        string $contractIdString,
        bool $hasCheckDigit,
        SeparatorPolicy $policy,
        string $standardName
    ): void {
        $follows = match ($policy) {
            SeparatorPolicy::Lenient => true,
            SeparatorPolicy::Consistent => self::hasConsistentSeparators(self::separatorsOf($contractIdString), $hasCheckDigit ? 3 : 2),
            SeparatorPolicy::Compact => self::separatorsOf($contractIdString) === '',
        };
        if (! $follows) {
            throw new ValidationException(
                "'{$contractIdString}' does not follow the " . strtoupper($policy->value) . " separator policy for {$standardName}"
            );
        }
    }

    public static function getIsoFullRegex(): string
    {
        return '/^'
               . CountryCode::getRegex()
               . '(?:-?)'
               . ProviderId::getRegex() // ProviderId contains the PartyCode regex
               . '(?:-?)'
               . self::ISO_INSTANCE_REGEX
               . '(?:(?:-?)'
               . self::CHECK_DIGIT_REGEX
               . ')?$/D';
    }

    public static function getEmi3FullRegex(): string
    {
        return '/^'
               . CountryCode::getRegex()
               . '(?:-?)'
               . ProviderId::getRegex() // ProviderId contains the PartyCode regex
               . '(?:-?)'
               . self::EMI3_INSTANCE_REGEX
               . '(?:(?:-?)'
               . self::CHECK_DIGIT_REGEX
               . ')?$/D';
    }

    public static function getDinFullRegex(): string
    {
        return '/^'
               . CountryCode::getRegex()
               . '(?:[*-]?)'
               . ProviderId::getRegex() // ProviderId contains the PartyCode regex
               . '(?:[*-]?)'
               . self::DIN_INSTANCE_REGEX
               . '(?:(?:[*-]?)'
               . self::CHECK_DIGIT_REGEX
               . ')?$/D';
    }

    public static function computeIsoCheckDigit(string $input): string
    {
        return CheckDigitIso::calculate($input);
    }

    public static function computeEmi3CheckDigit(string $input): string
    {
        return CheckDigitIso::calculate($input); // EMI3 also uses ISO check digit
    }

    public static function computeDinCheckDigit(string $input): string
    {
        return CheckDigitDin::calculate($input);
    }

    private static function separatorsOf(string $contractIdString): string
    {
        return preg_replace('/[A-Za-z0-9]/', '', $contractIdString) ?? '';
    }

    private static function hasConsistentSeparators(string $separators, int $positions): bool
    {
        return $separators === '' || $separators === str_repeat($separators[0], $positions);
    }

    /**
     * Throws when the instance value does not match its standard's pattern, so that a wrong
     * length or character is reported as `instance` rather than as a check-digit input error.
     *
     * @throws ValidationException
     */
    private static function assertInstance(string $instanceValue, string $instanceRegex, string $standardName): void
    {
        if (preg_match('/^' . $instanceRegex . '$/D', $instanceValue) !== 1) {
            throw new ValidationException(
                "{$instanceValue} is not a valid instance value for {$standardName} format",
                ParseFailureReason::Instance
            );
        }
    }
}
