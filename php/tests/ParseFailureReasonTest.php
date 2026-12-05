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

use Juherr\MobilityId\AbstractEvseId;
use Juherr\MobilityId\CheckDigitDin;
use Juherr\MobilityId\CheckDigitIso;
use Juherr\MobilityId\ContractIdDin;
use Juherr\MobilityId\ContractIdEmi3;
use Juherr\MobilityId\ContractIdIso;
use Juherr\MobilityId\CountryCode;
use Juherr\MobilityId\EvseId;
use Juherr\MobilityId\EvseIdDin;
use Juherr\MobilityId\EvseIdIso;
use Juherr\MobilityId\OperatorIdDin;
use Juherr\MobilityId\OperatorIdIso;
use Juherr\MobilityId\ParseFailureReason;
use Juherr\MobilityId\PartyId;
use Juherr\MobilityId\PhoneCountryCode;
use Juherr\MobilityId\ProviderId;
use Juherr\MobilityId\SeparatorPolicy;
use Juherr\MobilityId\ValidationException;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;

/**
 * Reason codes shared with the other ports; the vectors mirror `ts/test/try-parse.test.ts`.
 *
 * @internal
 */
final class ParseFailureReasonTest extends TestCase
{
    #[DataProvider('provideCodeIsTheTypeScriptStringCases')]
    public function testCodeIsTheTypeScriptString(string $code): void
    {
        self::assertSame($code, ParseFailureReason::from($code)->value);
    }

    /**
     * @return iterable<string, array{string}>
     */
    public static function provideCodeIsTheTypeScriptStringCases(): iterable
    {
        $codes = [
            'format',
            'country-code',
            'phone-country-code',
            'provider-id',
            'operator-id',
            'id-type',
            'power-outlet-id',
            'instance',
            'check-digit',
            'unconvertible',
        ];
        foreach ($codes as $code) {
            yield $code => [$code];
        }
    }

    public function testValidationExceptionDefaultsToFormatAndKeepsThePreviousException(): void
    {
        $previous = new \RuntimeException('cause');
        $exception = new ValidationException('message', previous: $previous);

        self::assertSame('message', $exception->getMessage());
        self::assertSame(ParseFailureReason::Format, $exception->reason);
        self::assertSame($previous, $exception->getPrevious());
        self::assertSame(0, $exception->getCode());
    }

    /**
     * @param \Closure(): mixed $call
     */
    #[DataProvider('provideComponentCases')]
    #[DataProvider('provideContractCases')]
    #[DataProvider('provideEvseIsoCases')]
    #[DataProvider('provideEvseDinCases')]
    #[DataProvider('provideEvseCases')]
    #[DataProvider('provideFromPartsCases')]
    #[DataProvider('provideTrailingNewlineCases')]
    public function testReason(\Closure $call, ParseFailureReason $reason, ?string $message = null): void
    {
        try {
            $call();
        } catch (ValidationException $e) {
            self::assertSame($reason, $e->reason);
            if ($message !== null) {
                self::assertSame($message, $e->getMessage());
            }

            return;
        }

        self::fail('Expected a ValidationException');
    }

    /**
     * @return iterable<string, array{\Closure(): mixed, ParseFailureReason, 2?: string}>
     */
    public static function provideComponentCases(): iterable
    {
        yield 'CountryCode ZZ' => [
            static fn (): CountryCode => CountryCode::of('ZZ'),
            ParseFailureReason::CountryCode,
            'Country Code must be valid according to ISO 3166-1 alpha-2. (Was: ZZ)',
        ];

        yield 'CountryCode N' => [static fn (): CountryCode => CountryCode::of('N'), ParseFailureReason::CountryCode];

        yield 'PhoneCountryCode +4A' => [static fn (): PhoneCountryCode => PhoneCountryCode::of('+4A'), ParseFailureReason::PhoneCountryCode];

        yield 'ProviderId T|M' => [static fn (): ProviderId => ProviderId::of('T|M'), ParseFailureReason::ProviderId];

        yield 'OperatorIdIso ABCD' => [static fn (): OperatorIdIso => OperatorIdIso::of('ABCD'), ParseFailureReason::OperatorId];

        yield 'OperatorIdDin 12A' => [static fn (): OperatorIdDin => OperatorIdDin::of('12A'), ParseFailureReason::OperatorId];

        yield 'PartyId of a DIN operator id longer than a party code' => [
            static fn (): PartyId => PartyId::of(PhoneCountryCode::of('+49'), OperatorIdDin::of('8100')),
            ParseFailureReason::ProviderId,
        ];

        yield 'checkDigitIso empty' => [static fn (): string => CheckDigitIso::calculate(''), ParseFailureReason::Format];

        yield 'checkDigitIso invalid character' => [static fn (): string => CheckDigitIso::calculate('NLTNM00012204|'), ParseFailureReason::Format];

        yield 'checkDigitDin invalid character' => [static fn (): string => CheckDigitDin::calculate('NLTNM01220|'), ParseFailureReason::Format];
    }

    /**
     * @return iterable<string, array{\Closure(): mixed, ParseFailureReason, 2?: string}>
     */
    public static function provideContractCases(): iterable
    {
        yield 'ISO wrong check digit' => [
            static fn (): ContractIdIso => ContractIdIso::of('NL-TNM-000122045-X'),
            ParseFailureReason::CheckDigit,
            "Given check digit 'X' is not equal to computed 'U'",
        ];

        yield 'ISO unknown country' => [static fn (): ContractIdIso => ContractIdIso::of('ZZ-TNM-000122045'), ParseFailureReason::CountryCode];

        yield 'ISO regex miss' => [static fn (): ContractIdIso => ContractIdIso::of('NLTNM076'), ParseFailureReason::Format];

        yield 'EMI3 regex miss' => [static fn (): ContractIdEmi3 => ContractIdEmi3::of('NL-TNM-000122045'), ParseFailureReason::Format];

        yield 'EMI3 wrong check digit' => [static fn (): ContractIdEmi3 => ContractIdEmi3::of('NL-TNM-C00122045-X'), ParseFailureReason::CheckDigit];

        yield 'EMI3 mixed separators under the consistent policy' => [
            static fn (): ContractIdEmi3 => ContractIdEmi3::of('NL-TNMC00122045K', SeparatorPolicy::Consistent),
            ParseFailureReason::Format,
        ];

        yield 'EMI3 consistent separators, wrong check digit' => [
            static fn (): ContractIdEmi3 => ContractIdEmi3::of('NL-TNM-C00122045-X', SeparatorPolicy::Consistent),
            ParseFailureReason::CheckDigit,
        ];

        yield 'DIN regex miss' => [
            static fn (): ContractIdDin => ContractIdDin::of('NL-TNM-00012'),
            ParseFailureReason::Format,
            "'NL-TNM-00012' is not a valid Contract Id for DIN SPEC 91286",
        ];

        yield 'DIN wrong check digit' => [static fn (): ContractIdDin => ContractIdDin::of('NL-TNM-012204-9'), ParseFailureReason::CheckDigit];

        yield 'ISO fromParts invalid provider' => [
            static fn (): ContractIdIso => ContractIdIso::ofParts(CountryCode::of('NL'), ProviderId::of('T|M'), '000122045'),
            ParseFailureReason::ProviderId,
        ];

        yield 'ISO fromParts short instance' => [
            static fn (): ContractIdIso => ContractIdIso::ofParts(CountryCode::of('NL'), ProviderId::of('TNM'), '0001'),
            ParseFailureReason::Instance,
            '0001 is not a valid instance value for ISO 15118-1 format',
        ];

        yield 'EMI3 fromParts instance without C' => [
            static fn (): ContractIdEmi3 => ContractIdEmi3::ofParts(CountryCode::of('NL'), ProviderId::of('TNM'), '000122045'),
            ParseFailureReason::Instance,
            '000122045 is not a valid instance value for EMI3 format',
        ];

        yield 'DIN fromParts long instance' => [
            static fn (): ContractIdDin => ContractIdDin::ofParts(CountryCode::of('NL'), ProviderId::of('TNM'), '0122045'),
            ParseFailureReason::Instance,
            '0122045 is not a valid instance value for DIN SPEC 91286 format',
        ];

        yield 'EMI3 to DIN without C0' => [
            static fn (): ContractIdDin => ContractIdEmi3::ofParts(CountryCode::of('NL'), ProviderId::of('TNM'), 'C10122045')->convertToDin(),
            ParseFailureReason::Unconvertible,
        ];

        yield 'ISO to DIN without 00' => [
            static fn (): ContractIdDin => ContractIdIso::of('NL-TNM-012345678-W')->convertToDin(),
            ParseFailureReason::Unconvertible,
            'NL-TNM-012345678-W cannot be converted to DIN SPEC 91286 format',
        ];

        yield 'ISO to EMI3 with an ISO instance' => [
            static fn (): ContractIdEmi3 => ContractIdIso::of('NL-TNM-000122045-U')->convertToEmi3(),
            ParseFailureReason::Unconvertible,
            'NL-TNM-000122045-U cannot be converted to EMI3 format',
        ];

        yield 'DIN to DIN' => [
            static fn (): ContractIdDin => ContractIdDin::of('NL-TNM-012204-5')->convertToDin(),
            ParseFailureReason::Unconvertible,
            'Conversion from Juherr\MobilityId\ContractIdDin to ContractIdDin is not supported.',
        ];

        yield 'ISO to ISO' => [
            static fn (): ContractIdIso => ContractIdIso::of('NL-TNM-000122045-U')->convertToIso(),
            ParseFailureReason::Unconvertible,
            'Conversion from Juherr\MobilityId\ContractIdIso to ContractIdIso is not supported.',
        ];
    }

    /**
     * @return iterable<string, array{\Closure(): mixed, ParseFailureReason, 2?: string}>
     */
    public static function provideEvseIsoCases(): iterable
    {
        $cases = [
            'FR*DEMO*E1' => ParseFailureReason::OperatorId,
            'NL*TNM*840*6487' => ParseFailureReason::IdType,
            'ZZ*TNM*E840' => ParseFailureReason::CountryCode,
            'F1*TNM*E840' => ParseFailureReason::CountryCode,
            'ZZ*TNM*840' => ParseFailureReason::CountryCode,
            'NL*TNM*E' => ParseFailureReason::PowerOutletId,
            'NL*TNM*E' . str_repeat('7', 32) => ParseFailureReason::PowerOutletId,
            'NL*TNM*E84é' => ParseFailureReason::PowerOutletId,
            'NLDEMOE1' => ParseFailureReason::Format,
            'NL*TNM' => ParseFailureReason::Format,
            'NLTNM*E84é' => ParseFailureReason::Format,
            'DEAB7E840*6487*1é' => ParseFailureReason::Format,
            'NL*TNME' . str_repeat('7', 32) . '*1' => ParseFailureReason::Format,
            '' => ParseFailureReason::Format,
            // Each format guard of the diagnosis on its own, with segments that would otherwise
            // name a component: compact country and operator, an operator glued to the id type.
            'NLTNM*TNM*E1' => ParseFailureReason::Format,
            'NL*TNME|*E1' => ParseFailureReason::Format,
            // The same guards only apply at the start of their segment, and the id type is
            // matched case-insensitively.
            '1ABCDE*TNM*E1' => ParseFailureReason::CountryCode,
            'NL*|TNME*E1' => ParseFailureReason::OperatorId,
            'NL*TNM*e84é' => ParseFailureReason::PowerOutletId,
        ];
        foreach ($cases as $raw => $reason) {
            yield 'EvseIdIso ' . $raw => [static fn (): EvseIdIso => EvseIdIso::of($raw), $reason];
        }

        yield 'EvseIdIso ZZ*TNM*E840 message' => [
            static fn (): EvseIdIso => EvseIdIso::of('ZZ*TNM*E840'),
            ParseFailureReason::CountryCode,
            'Country Code must be valid according to ISO 3166-1 alpha-2. (Was: ZZ)',
        ];

        yield 'EvseIdIso NL*TNM*840*6487 message' => [
            static fn (): EvseIdIso => EvseIdIso::of('NL*TNM*840*6487'),
            ParseFailureReason::IdType,
            "'NL*TNM*840*6487' is not a valid ISO EVSE ID",
        ];
    }

    /**
     * @return iterable<string, array{\Closure(): mixed, ParseFailureReason, 2?: string}>
     */
    public static function provideEvseDinCases(): iterable
    {
        $cases = [
            '+4A*810*000' => ParseFailureReason::PhoneCountryCode,
            '+49*AB7*840' => ParseFailureReason::OperatorId,
            '+49*810*00A' => ParseFailureReason::PowerOutletId,
            '+49810000' => ParseFailureReason::Format,
            '+49810*000*00A' => ParseFailureReason::Format,
            '+49*8100001*438' => ParseFailureReason::Format,
            '+49*810' => ParseFailureReason::Format,
            // The overlong digit runs are format only when the whole segment is digits.
            '+4981A*810*000' => ParseFailureReason::PhoneCountryCode,
            'A4981*810*000' => ParseFailureReason::PhoneCountryCode,
            '+49*1234567A*000' => ParseFailureReason::OperatorId,
            '+49*A1234567*000' => ParseFailureReason::OperatorId,
        ];
        foreach ($cases as $raw => $reason) {
            yield 'EvseIdDin ' . $raw => [static fn (): EvseIdDin => EvseIdDin::of($raw), $reason];
        }

        yield 'EvseIdDin ofParts with an ISO country code' => [
            static fn (): EvseIdDin => EvseIdDin::ofParts(CountryCode::of('DE'), OperatorIdDin::of('810'), '000'),
            ParseFailureReason::PhoneCountryCode,
        ];

        yield 'EvseIdDin ofParts invalid power outlet' => [
            static fn (): EvseIdDin => EvseIdDin::ofParts(PhoneCountryCode::of('+49'), OperatorIdDin::of('810'), 'abc'),
            ParseFailureReason::PowerOutletId,
        ];

        yield 'EvseIdIso ofParts invalid power outlet' => [
            static fn (): EvseIdIso => EvseIdIso::ofParts(CountryCode::of('NL'), OperatorIdIso::of('TNM'), '84é'),
            ParseFailureReason::PowerOutletId,
        ];
    }

    /**
     * @return iterable<string, array{\Closure(): mixed, ParseFailureReason, 2?: string}>
     */
    public static function provideEvseCases(): iterable
    {
        $cases = [
            'DEAB7E840*6487*1é' => ParseFailureReason::Format,
            '+49810*000*00A' => ParseFailureReason::Format,
            '*NL*TNM*E840' => ParseFailureReason::Format,
            'FR*DEMO*E1' => ParseFailureReason::OperatorId,
            'NL*TNM*840*6487' => ParseFailureReason::IdType,
            '+49*AB7*840' => ParseFailureReason::OperatorId,
            '49*810*00A' => ParseFailureReason::PowerOutletId,
        ];
        foreach ($cases as $raw => $reason) {
            yield 'EvseId ' . $raw => [static fn (): AbstractEvseId => EvseId::of($raw), $reason];
        }

        yield 'EvseId NL*TNM*840*6487 message' => [
            static fn (): AbstractEvseId => EvseId::of('NL*TNM*840*6487'),
            ParseFailureReason::IdType,
            "'NL*TNM*840*6487' is not a valid ISO EVSE ID ('NL*TNM*840*6487' is not a valid ISO EVSE ID) "
            . "and not a valid DIN EVSE ID ('NL*TNM*840*6487' is not a valid DIN EVSE ID)",
        ];
    }

    /**
     * @return iterable<string, array{\Closure(): mixed, ParseFailureReason, 2?: string}>
     */
    public static function provideFromPartsCases(): iterable
    {
        yield 'EvseId fromParts ZZ TNM 840' => [static fn (): AbstractEvseId => EvseId::ofParts('ZZ', 'TNM', '840'), ParseFailureReason::CountryCode];

        yield 'EvseId fromParts NL DEMO 840' => [static fn (): AbstractEvseId => EvseId::ofParts('NL', 'DEMO', '840'), ParseFailureReason::OperatorId];

        yield 'EvseId fromParts NL TNM 84é' => [static fn (): AbstractEvseId => EvseId::ofParts('NL', 'TNM', '84é'), ParseFailureReason::PowerOutletId];

        yield 'EvseId fromParts +49 AB7 840 (DIN wins)' => [static fn (): AbstractEvseId => EvseId::ofParts('+49', 'AB7', '840'), ParseFailureReason::OperatorId];

        yield 'EvseId fromParts +49 810 84A (DIN outlet beats ISO country)' => [
            static fn (): AbstractEvseId => EvseId::ofParts('+49', '810', '84A'),
            ParseFailureReason::PowerOutletId,
        ];
    }

    /**
     * A valid identifier followed by "\n": the vectors of `TrailingNewlineTest`, through the strict
     * factories. A contract id is rejected by its format before its separators are checked.
     *
     * @return iterable<string, array{\Closure(): mixed, ParseFailureReason, 2?: string}>
     */
    public static function provideTrailingNewlineCases(): iterable
    {
        yield 'trailing newline CountryCode' => [static fn (): CountryCode => CountryCode::of("NL\n"), ParseFailureReason::CountryCode];

        yield 'trailing newline PhoneCountryCode' => [static fn (): PhoneCountryCode => PhoneCountryCode::of("+49\n"), ParseFailureReason::PhoneCountryCode];

        yield 'trailing newline ProviderId' => [static fn (): ProviderId => ProviderId::of("TNM\n"), ParseFailureReason::ProviderId];

        yield 'trailing newline OperatorIdIso' => [static fn (): OperatorIdIso => OperatorIdIso::of("TNM\n"), ParseFailureReason::OperatorId];

        yield 'trailing newline OperatorIdDin' => [static fn (): OperatorIdDin => OperatorIdDin::of("810\n"), ParseFailureReason::OperatorId];

        foreach (SeparatorPolicy::cases() as $policy) {
            yield "trailing newline ISO, {$policy->value}" => [
                static fn (): ContractIdIso => ContractIdIso::of("NL-TNM-000122045-U\n", $policy),
                ParseFailureReason::Format,
                "'NL-TNM-000122045-U\n' is not a valid Contract Id for ISO 15118-1",
            ];

            yield "trailing newline EMI3, {$policy->value}" => [
                static fn (): ContractIdEmi3 => ContractIdEmi3::of("NL-TNM-C00122045-K\n", $policy),
                ParseFailureReason::Format,
                "'NL-TNM-C00122045-K\n' is not a valid Contract Id for EMI3",
            ];

            yield "trailing newline DIN, {$policy->value}" => [
                static fn (): ContractIdDin => ContractIdDin::of("NL-TNM-012204-5\n", $policy),
                ParseFailureReason::Format,
                "'NL-TNM-012204-5\n' is not a valid Contract Id for DIN SPEC 91286",
            ];
        }

        yield 'trailing newline ISO fromParts instance' => [
            static fn (): ContractIdIso => ContractIdIso::ofParts(CountryCode::of('NL'), ProviderId::of('TNM'), "000122045\n"),
            ParseFailureReason::Instance,
        ];

        yield 'trailing newline ISO fromParts check digit' => [
            static fn (): ContractIdIso => ContractIdIso::ofParts(CountryCode::of('NL'), ProviderId::of('TNM'), '000122045', "U\n"),
            ParseFailureReason::CheckDigit,
        ];

        yield 'trailing newline EvseIdIso' => [static fn (): EvseIdIso => EvseIdIso::of("NL*TNM*E840\n"), ParseFailureReason::PowerOutletId];

        yield 'trailing newline EvseIdDin' => [static fn (): EvseIdDin => EvseIdDin::of("+49*810*000\n"), ParseFailureReason::PowerOutletId];

        yield 'trailing newline EvseId, ISO shape' => [static fn (): AbstractEvseId => EvseId::of("NL*TNM*E840\n"), ParseFailureReason::PowerOutletId];

        yield 'trailing newline EvseId, DIN shape' => [static fn (): AbstractEvseId => EvseId::of("+49*810*000\n"), ParseFailureReason::PowerOutletId];

        yield 'trailing newline EvseId fromParts, ISO outlet' => [static fn (): AbstractEvseId => EvseId::ofParts('NL', 'TNM', "840\n"), ParseFailureReason::PowerOutletId];

        yield 'trailing newline EvseId fromParts, DIN outlet' => [static fn (): AbstractEvseId => EvseId::ofParts('+49', '810', "000\n"), ParseFailureReason::PowerOutletId];

        // A newline ending an overlong digit run is not a digit run: the segment is named.
        yield 'trailing newline EvseIdDin country segment' => [static fn (): EvseIdDin => EvseIdDin::of("+4981\n*810*000"), ParseFailureReason::PhoneCountryCode];

        yield 'trailing newline EvseIdDin operator segment' => [static fn (): EvseIdDin => EvseIdDin::of("+49*8100001\n*000"), ParseFailureReason::OperatorId];

        // The decoder would reject the newline too; the message shows the character check did.
        yield 'trailing newline checkDigitIso' => [
            static fn (): string => CheckDigitIso::calculate("NLTNM00012204\n"),
            ParseFailureReason::Format,
            "Code must consist of uppercase ASCII letters and digits. (Was: NLTNM00012204\n)",
        ];

        yield 'trailing newline checkDigitDin' => [static fn (): string => CheckDigitDin::calculate("NLTNM01220\n"), ParseFailureReason::Format];
    }
}
