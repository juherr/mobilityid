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

namespace Juherr\MobilityId\Tests;

use Juherr\MobilityId\ContractIdDin;
use Juherr\MobilityId\ContractIdEmi3;
use Juherr\MobilityId\ContractIdIso;
use Juherr\MobilityId\ContractIdParser;
use Juherr\MobilityId\CountryCode;
use Juherr\MobilityId\EvseId;
use Juherr\MobilityId\EvseIdDin;
use Juherr\MobilityId\EvseIdIso;
use Juherr\MobilityId\EvseIdParser;
use Juherr\MobilityId\OperatorIdDin;
use Juherr\MobilityId\OperatorIdIso;
use Juherr\MobilityId\PartyId;
use Juherr\MobilityId\PhoneCountryCode;
use Juherr\MobilityId\ProviderId;
use Juherr\MobilityId\SeparatorPolicy;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;

/**
 * A bare PCRE `$` also matches right before a final "\n", so every anchored pattern needs the `D`
 * modifier. A valid identifier followed by "\n" is rejected by every entry point; the vectors are
 * shared with every port, and the strict factories' reasons are in `ParseFailureReasonTest`.
 *
 * @internal
 */
final class TrailingNewlineTest extends TestCase
{
    /**
     * @param \Closure(): mixed $forgiving
     */
    #[DataProvider('provideForgivingParserRejectsCases')]
    public function testForgivingParserRejects(\Closure $forgiving): void
    {
        self::assertContains($forgiving(), [null, false]);
    }

    /**
     * @return iterable<string, array{\Closure(): mixed}>
     */
    public static function provideForgivingParserRejectsCases(): iterable
    {
        yield 'country code' => [static fn (): bool => CountryCode::isValid("NL\n")];

        yield 'phone country code' => [static fn (): bool => PhoneCountryCode::isValid("+49\n")];

        yield 'provider id' => [static fn (): bool => ProviderId::isValid("TNM\n")];

        yield 'ISO operator id' => [static fn (): bool => OperatorIdIso::isValid("TNM\n")];

        yield 'DIN operator id' => [static fn (): bool => OperatorIdDin::isValid("810\n")];

        yield 'party id' => [static fn (): ?PartyId => PartyId::parse("NL-TNM\n")];

        foreach (SeparatorPolicy::cases() as $policy) {
            yield "ISO contract id, {$policy->value}" => [static fn (): ?ContractIdIso => ContractIdIso::opt("NL-TNM-000122045-U\n", $policy)];

            yield "EMI3 contract id, {$policy->value}" => [static fn (): ?ContractIdEmi3 => ContractIdEmi3::opt("NL-TNM-C00122045-K\n", $policy)];

            yield "DIN contract id, {$policy->value}" => [static fn (): ?ContractIdDin => ContractIdDin::opt("NL-TNM-012204-5\n", $policy)];
        }

        yield 'ISO EVSE id' => [static fn (): ?EvseIdIso => EvseIdIso::opt("NL*TNM*E840\n")];

        yield 'DIN EVSE id' => [static fn (): ?EvseIdDin => EvseIdDin::opt("+49*810*000\n")];

        yield 'EVSE id, ISO shape' => [static fn (): mixed => EvseId::opt("NL*TNM*E840\n")];

        yield 'EVSE id, DIN shape' => [static fn (): mixed => EvseId::opt("+49*810*000\n")];
    }

    #[DataProvider('providePublicFullRegexRejectsCases')]
    public function testPublicFullRegexRejects(string $regex, string $valid): void
    {
        self::assertSame(1, preg_match($regex, $valid));
        self::assertSame(0, preg_match($regex, $valid . "\n"));
    }

    /**
     * @return iterable<string, array{string, string}>
     */
    public static function providePublicFullRegexRejectsCases(): iterable
    {
        yield 'ISO contract id' => [ContractIdParser::getIsoFullRegex(), 'NL-TNM-000122045-U'];

        yield 'EMI3 contract id' => [ContractIdParser::getEmi3FullRegex(), 'NL-TNM-C00122045-K'];

        yield 'DIN contract id' => [ContractIdParser::getDinFullRegex(), 'NL-TNM-012204-5'];

        yield 'ISO EVSE id' => [EvseIdParser::getIsoEvseIdRegex(), 'NL*TNM*E840'];

        yield 'DIN EVSE id' => [EvseIdParser::getDinEvseIdRegex(), '+49*810*000'];
    }
}
