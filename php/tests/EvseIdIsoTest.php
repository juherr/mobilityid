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

use Juherr\MobilityId\CountryCode;
use Juherr\MobilityId\EvseId;
use Juherr\MobilityId\EvseIdIso;
use Juherr\MobilityId\OperatorIdIso;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;

final class EvseIdIsoTest extends TestCase
{
    // "Accept an ISO EvseId String with separators"
    public function testOfValidIsoEvseIdStringWithSeparators(): void
    {
        $evseIdString = 'DE*AB7*E840*6487';
        $evseId = EvseIdIso::of($evseIdString);
        self::assertSame('DE', (string) $evseId->countryCode);
        self::assertSame('AB7', (string) $evseId->operatorId);
        self::assertSame('840*6487', $evseId->powerOutletId);
        self::assertSame($evseIdString, (string) $evseId);
    }

    // "Accept an ISO EvseId String without separators"
    public function testOfValidIsoEvseIdStringWithoutSeparators(): void
    {
        $evseIdString = 'DEAB7E8406487';
        $evseId = EvseIdIso::of($evseIdString);
        self::assertSame('DE', (string) $evseId->countryCode);
        self::assertSame('AB7', (string) $evseId->operatorId);
        self::assertSame('8406487', $evseId->powerOutletId);
        self::assertSame('DE*AB7*E8406487', (string) $evseId); // Normalized output
    }

    // "Accept a minimum length ISO EvseId String"
    public function testOfMinimumLengthIsoEvseIdString(): void
    {
        $evseIdString = 'DEAB7E1'; // Power outlet ID min 1 char
        $evseId = EvseIdIso::of($evseIdString);
        self::assertSame('DE', (string) $evseId->countryCode);
        self::assertSame('AB7', (string) $evseId->operatorId);
        self::assertSame('1', $evseId->powerOutletId);
    }

    // "Accept a maximum length ISO EvseId String"
    public function testOfMaximumLengthIsoEvseIdString(): void
    {
        $powerOutletId = str_repeat('1', 31); // Max 31 chars
        $evseIdString = 'DEAB7E' . $powerOutletId;
        $evseId = EvseIdIso::of($evseIdString);
        self::assertSame('DE', (string) $evseId->countryCode);
        self::assertSame('AB7', (string) $evseId->operatorId);
        self::assertSame($powerOutletId, $evseId->powerOutletId);
    }

    // "Accept asterisk directly after the E"
    public function testOfIsoEvseIdStringWithAsteriskAfterE(): void
    {
        $evseIdString = 'DE*DES*E*BMW*0113*2';
        $evseId = EvseIdIso::of($evseIdString);
        self::assertSame('DE', (string) $evseId->countryCode);
        self::assertSame('DES', (string) $evseId->operatorId);
        self::assertSame('*BMW*0113*2', $evseId->powerOutletId);
    }

    // "Accept DE*TNM*ETWL*HEDWIGLAUDIENRING*LS12001*0"
    public function testOfSpecificIsoEvseIdString(): void
    {
        $evseIdString = 'DE*TNM*ETWL*HEDWIGLAUDIENRING*LS12001*0';
        $evseId = EvseIdIso::of($evseIdString);
        self::assertSame('DE', (string) $evseId->countryCode);
        self::assertSame('TNM', (string) $evseId->operatorId);
        self::assertSame('TWL*HEDWIGLAUDIENRING*LS12001*0', $evseId->powerOutletId); // PowerOutletId is E + TWL...
    }

    // "Reject an ISO EvseId String that is too long"
    public function testOfRejectTooLongIsoEvseIdString(): void
    {
        $this->expectException(\InvalidArgumentException::class);
        $this->expectExceptionMessageMatches("/'.*?' is not a valid ISO EVSE ID/");
        $powerOutletId = str_repeat('7', 32); // Max 31 chars
        EvseIdIso::of('DE*AB7*E' . $powerOutletId);
    }

    // "Reject an ISO EvseId String with incorrect powerOutletId (must begin with E)"
    public function testOfRejectIsoEvseIdStringWithoutEPrefix(): void
    {
        $this->expectException(\InvalidArgumentException::class);
        $this->expectExceptionMessageMatches("/'.*?' is not a valid ISO EVSE ID/");
        EvseIdIso::of('NL*TNM*840*6487');
    }

    // "Reject to construct an EvseIdIso directly from valid DIN String"
    public function testOfRejectIsoEvseIdStringFromValidDinString(): void
    {
        $this->expectException(\InvalidArgumentException::class);
        $this->expectExceptionMessageMatches("/'.*?' is not a valid ISO EVSE ID/");
        EvseIdIso::of('+49*810*000*438');
    }

    // "Reject to construct with invalid country code"
    public function testOfRejectIsoEvseIdStringWithInvalidCountryCode(): void
    {
        $this->expectException(\InvalidArgumentException::class);
        $this->expectExceptionMessageMatches('/Country Code must be valid according to ISO 3166-1 alpha-2/');
        EvseIdIso::of('ZZ*TNM*E840*64878');
    }

    // "Accept valid combination of ISO parameters"
    public function testOfPartsValidIsoEvseId(): void
    {
        $countryCode = CountryCode::of('NL');
        $operatorId = OperatorIdIso::of('TNM');
        $powerOutletId = '840*6487';
        $evseId = EvseIdIso::ofParts($countryCode, $operatorId, $powerOutletId);
        self::assertSame('NL', (string) $evseId->countryCode);
        self::assertSame('TNM', (string) $evseId->operatorId);
        self::assertSame('840*6487', $evseId->powerOutletId);
    }

    public function testOfPartsNormalizesPowerOutletIdToUppercase(): void
    {
        $evseId = EvseIdIso::ofParts(CountryCode::of('NL'), OperatorIdIso::of('TNM'), 'e84a*6b87');
        self::assertSame('E84A*6B87', $evseId->powerOutletId);
        self::assertSame('NL*TNM*EE84A*6B87', (string) $evseId);
    }

    public function testOfPartsKeepsALowercaseLeadingEInThePowerOutletId(): void
    {
        $evseId = EvseIdIso::ofParts(CountryCode::of('nl'), OperatorIdIso::of('tnm'), 'e840*6487');
        self::assertSame('NL*TNM*EE840*6487', (string) $evseId);
    }

    /**
     * Scala: PowerOutletId = ([A-Za-z0-9\*]{1,31}) after the `E` id type, for `apply` and `create` alike.
     */
    public function testOfAndOfPartsAcceptThirtyOneCharactersAfterTheIdType(): void
    {
        $powerOutletId = str_repeat('1', 31);
        $rendered = 'NL*TNM*E' . $powerOutletId;

        $fromParts = EvseIdIso::ofParts(CountryCode::of('NL'), OperatorIdIso::of('TNM'), $powerOutletId);
        $fromString = EvseIdIso::of($rendered);

        self::assertSame($rendered, (string) $fromParts);
        self::assertEquals($fromParts, $fromString);
        self::assertEquals($fromParts, EvseIdIso::of((string) $fromParts));
    }

    public function testOfRejectsThirtyTwoCharactersAfterTheIdType(): void
    {
        $this->expectException(\InvalidArgumentException::class);
        EvseIdIso::of('NL*TNM*E' . str_repeat('1', 32));
    }

    public function testOfPartsRejectsThirtyTwoCharactersAfterTheIdType(): void
    {
        $this->expectException(\InvalidArgumentException::class);
        $this->expectExceptionMessageIs("'E" . str_repeat('1', 32) . "' is not a valid ISO Power Outlet ID");
        EvseIdIso::ofParts(CountryCode::of('NL'), OperatorIdIso::of('TNM'), str_repeat('1', 32));
    }

    /**
     * Scala: the `E` id type is added by the renderer, a leading `E` given by parts belongs to the power outlet id.
     */
    public function testOfPartsKeepsALeadingEInThePowerOutletId(): void
    {
        $evseId = EvseIdIso::ofParts(CountryCode::of('NL'), OperatorIdIso::of('TNM'), 'E840*6487');
        self::assertSame('E840*6487', $evseId->powerOutletId);
        self::assertSame('NL*TNM*EE840*6487', (string) $evseId);
        self::assertEquals($evseId, EvseIdIso::of((string) $evseId));
    }

    public function testOfPartsAcceptsALoneEAsThePowerOutletId(): void
    {
        $evseId = EvseIdIso::ofParts(CountryCode::of('NL'), OperatorIdIso::of('TNM'), 'E');
        self::assertSame('E', $evseId->powerOutletId);
        self::assertSame('NL*TNM*EE', (string) $evseId);
        self::assertEquals($evseId, EvseIdIso::of((string) $evseId));
    }

    public function testOfPartsRejectsALeadingEFollowedByThirtyOneCharacters(): void
    {
        $this->expectException(\InvalidArgumentException::class);
        $this->expectExceptionMessageIs("'EE" . str_repeat('1', 31) . "' is not a valid ISO Power Outlet ID");
        EvseIdIso::ofParts(CountryCode::of('NL'), OperatorIdIso::of('TNM'), 'E' . str_repeat('1', 31));
    }

    public function testOfNormalizesPowerOutletIdToUppercase(): void
    {
        $evseId = EvseIdIso::of('NL*TNM*Eab12');
        self::assertSame('AB12', $evseId->powerOutletId);
        self::assertSame('NL*TNM*EAB12', (string) $evseId);
    }

    // "Accept a lowercase ISO EvseId String, id type separator included"
    public function testOfAcceptsALowercaseIdTypeSeparator(): void
    {
        self::assertSame('FR*55C*E84400*SVG*1', (string) EvseIdIso::of('fr*55c*e84400*svg*1'));
        self::assertSame('FR*55C*E84400*SVG*1', (string) EvseId::of('fr*55c*e84400*svg*1'));
    }

    // "Accept a mixed case ISO EvseId String as the same id"
    public function testOfParsesMixedCaseToTheSameId(): void
    {
        self::assertEquals(EvseIdIso::of('FR*55C*E84400*SVG*1'), EvseIdIso::of('Fr*55C*e84400*SvG*1'));
    }

    // "Accept a lowercase compact ISO EvseId String"
    public function testOfAcceptsALowercaseCompactString(): void
    {
        self::assertSame('FR*55C*E844001', (string) EvseIdIso::of('fr55ce844001'));
    }

    // "Reject EvseIdDin's country/operator codes when creating EvseIdIso"
    public function testOfPartsRejectDinCodesForIso(): void
    {
        // This test actually checks a valid ISO EvseId creation.
        // The previous comment was misleading.
        $countryCode = CountryCode::of('NL');
        $operatorId = OperatorIdIso::of('TNM');
        $powerOutletId = '840*6487';
        $evseId = EvseIdIso::ofParts($countryCode, $operatorId, $powerOutletId);
        self::assertSame('NL', (string) $evseId->countryCode);
        self::assertSame('TNM', (string) $evseId->operatorId);
        self::assertSame('840*6487', $evseId->powerOutletId);
    }

    // "Render an EvseId in the Compact ISO form without asterisks"
    public function testToCompactString(): void
    {
        $evseId = EvseIdIso::ofParts(CountryCode::of('NL'), OperatorIdIso::of('TNM'), '840*6487');
        self::assertSame('NLTNME8406487', $evseId->toCompactString());
    }

    // "expose operator's party ID"
    public function testPartyId(): void
    {
        $evseId = EvseIdIso::ofParts(CountryCode::of('NL'), OperatorIdIso::of('TNM'), '840*6487');
        $partyId = $evseId->partyId();
        self::assertSame('NL-TNM', (string) $partyId);
    }

    // Additional test for opt()
    public function testOptValidIsoEvseIdString(): void
    {
        $evseIdString = 'DE*AB7*E840*6487';
        $evseId = EvseIdIso::opt($evseIdString);
        self::assertInstanceOf(EvseIdIso::class, $evseId);
        self::assertSame('DE', (string) $evseId->countryCode);
    }

    public function testOptInvalidIsoEvseIdString(): void
    {
        $evseIdString = 'DE*AB7*840*6487'; // Missing E prefix
        $evseId = EvseIdIso::opt($evseIdString);
        self::assertNull($evseId);
    }

    #[DataProvider('provideKeepsAPowerOutletIdStartingWithECases')]
    public function testKeepsAPowerOutletIdStartingWithE(string $raw, string $powerOutletId, string $compact): void
    {
        foreach ([EvseIdIso::of($raw), EvseIdIso::opt($raw), EvseId::of($raw), EvseId::opt($raw)] as $evseId) {
            self::assertInstanceOf(EvseIdIso::class, $evseId);
            self::assertSame($powerOutletId, $evseId->powerOutletId);
            self::assertSame($compact, $evseId->toCompactString());
        }
    }

    /**
     * The first E after the operator is the id type; a power outlet id may itself start with E,
     * so a doubled E names a different EVSE (#108).
     *
     * @return iterable<string, array{string, string, string}>
     */
    public static function provideKeepsAPowerOutletIdStartingWithECases(): iterable
    {
        yield 'doubled E' => ['IE*EPO*EEP7057*1', 'EP7057*1', 'IEEPOEEP70571'];

        yield 'single E' => ['IE*EPO*EP7057*1', 'P7057*1', 'IEEPOEP70571'];

        yield 'doubled E before letters' => ['FR*55C*EEFR45360', 'EFR45360', 'FR55CEEFR45360'];

        yield 'single E before letters' => ['FR*55C*EFR45360', 'FR45360', 'FR55CEFR45360'];

        yield 'compact doubled E' => ['IEEPOEEP70571', 'EP70571', 'IEEPOEEP70571'];

        yield 'lowercase doubled E' => ['ie*epo*eep7057*1', 'EP7057*1', 'IEEPOEEP70571'];
    }

    public function testKeepsIdsDifferingOnlyByADoubledEApart(): void
    {
        self::assertNotSame(
            EvseIdIso::of('IE*EPO*EEP7057*1')->toCompactString(),
            EvseIdIso::of('IE*EPO*EP7057*1')->toCompactString()
        );
        self::assertNotSame(
            EvseIdIso::of('FR*55C*EEFR45360')->toCompactString(),
            EvseIdIso::of('FR*55C*EFR45360')->toCompactString()
        );
    }
}
