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

use Juherr\MobilityId\AbstractContractId;
use Juherr\MobilityId\ContractIdDin;
use Juherr\MobilityId\ContractIdEmi3;
use Juherr\MobilityId\ContractIdIso;
use Juherr\MobilityId\ParseFailureReason;
use Juherr\MobilityId\SeparatorPolicy;
use Juherr\MobilityId\ValidationException;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;

final class ContractIdSeparatorPolicyTest extends TestCase
{
    private const string ISO_RENDERED = 'NL-TNM-C00122045-K';

    private const string DIN_RENDERED = 'NL-TNM-122045-0';

    #[DataProvider('provideFollowsTheSeparatorMatrixCases')]
    public function testFollowsTheSeparatorMatrix(
        string $standard,
        string $input,
        SeparatorPolicy $policy,
        ?ParseFailureReason $expected,
        ?ParseFailureReason $lenient,
        string $rendered
    ): void {
        if (! $expected instanceof ParseFailureReason) {
            self::assertSame($rendered, (string) $this->of($standard, $input, $policy));
            self::assertSame($rendered, (string) $this->opt($standard, $input, $policy));

            return;
        }

        self::assertNull($this->opt($standard, $input, $policy));

        try {
            $this->of($standard, $input, $policy);
        } catch (ValidationException $e) {
            self::assertSame($expected, $e->reason);
            if ($lenient !== $expected) {
                // Only a rejection by the policy itself carries the policy message.
                self::assertSame(
                    "'{$input}' does not follow the " . strtoupper($policy->value) . ' separator policy for ' . $this->standardName($standard),
                    $e->getMessage()
                );
            } else {
                self::assertStringNotContainsString('separator policy', $e->getMessage());
            }

            return;
        }

        self::fail('Expected a ValidationException');
    }

    /**
     * @return iterable<string, array{string, string, SeparatorPolicy, ?ParseFailureReason, ?ParseFailureReason, string}>
     */
    public static function provideFollowsTheSeparatorMatrixCases(): iterable
    {
        foreach (['ISO', 'EMI3'] as $standard) {
            yield from self::cases($standard, self::isoAndEmi3Rows(), self::ISO_RENDERED);
        }

        yield from self::cases('DIN', self::dinRows(), self::DIN_RENDERED);
    }

    public function testDefaultEntryPointsApplyTheConsistentPolicy(): void
    {
        $this->assertConsistentRejection(
            static fn (): ContractIdIso => ContractIdIso::of('NL-TNMC00122045K'),
            "'NL-TNMC00122045K' does not follow the CONSISTENT separator policy for ISO 15118-1"
        );
        $this->assertConsistentRejection(
            static fn (): ContractIdEmi3 => ContractIdEmi3::of('NLTNMC00122045-K'),
            "'NLTNMC00122045-K' does not follow the CONSISTENT separator policy for EMI3"
        );
        $this->assertConsistentRejection(
            static fn (): ContractIdDin => ContractIdDin::of('NL*TNM-122045*0'),
            "'NL*TNM-122045*0' does not follow the CONSISTENT separator policy for DIN SPEC 91286"
        );
        self::assertNull(ContractIdIso::opt('NL-TNMC00122045K'));
        self::assertNull(ContractIdEmi3::opt('NLTNMC00122045-K'));
        self::assertNull(ContractIdDin::opt('NL*TNM-122045*0'));

        self::assertSame(self::ISO_RENDERED, (string) ContractIdIso::of('NL-TNM-C00122045'));
        self::assertSame(self::ISO_RENDERED, (string) ContractIdEmi3::opt('NLTNMC00122045K'));
        self::assertSame(self::ISO_RENDERED, (string) ContractIdIso::of('NL-TNM-C00122045-K'));
        self::assertSame(self::DIN_RENDERED, (string) ContractIdDin::of('NL*TNM*122045*0'));
        self::assertSame(self::DIN_RENDERED, (string) ContractIdDin::opt('NL*TNM*122045*0'));
    }

    public function testExplicitLenientPolicyKeepsTheOldBehaviour(): void
    {
        self::assertSame(self::ISO_RENDERED, (string) ContractIdIso::of('NL-TNMC00122045K', SeparatorPolicy::Lenient));
        self::assertSame(self::ISO_RENDERED, (string) ContractIdEmi3::opt('NLTNMC00122045-K', SeparatorPolicy::Lenient));
        self::assertSame(self::DIN_RENDERED, (string) ContractIdDin::of('NL*TNM-122045*0', SeparatorPolicy::Lenient));
    }

    /**
     * @param \Closure(): AbstractContractId $parse
     */
    private function assertConsistentRejection(\Closure $parse, string $message): void
    {
        try {
            $parse();
        } catch (ValidationException $e) {
            self::assertSame(ParseFailureReason::Format, $e->reason);
            self::assertSame($message, $e->getMessage());

            return;
        }

        self::fail('Expected a ValidationException');
    }

    /**
     * The shared cross-port matrix (#127): input, then the outcome under LENIENT, CONSISTENT,
     * COMPACT (null when it parses). The rows apply to both ISO and EMI3.
     *
     * @return list<array{string, ?ParseFailureReason, ?ParseFailureReason, ?ParseFailureReason}>
     */
    private static function isoAndEmi3Rows(): array
    {
        $format = ParseFailureReason::Format;
        $checkDigit = ParseFailureReason::CheckDigit;

        return [
            ['NL-TNM-C00122045-K', null, null, $format],
            ['NLTNMC00122045K', null, null, null],
            ['NLTNMC00122045', null, null, null],
            ['NL-TNM-C00122045', null, null, $format],
            ['nl-tnm-c00122045-k', null, null, $format],
            ['NL-TNM-C00122045K', null, $format, $format],
            ['NL-TNMC00122045-K', null, $format, $format],
            ['NLTNMC00122045-K', null, $format, $format],
            ['NL-TNMC00122045K', null, $format, $format],
            ['NLTNM-C00122045', null, $format, $format],
            ['NL-TNMC00122045X', $checkDigit, $format, $format],
            ['NL-TNM-C00122045-X', $checkDigit, $checkDigit, $format],
            ['NL-TNM-C00122045-', $format, $format, $format],
            ['NL*TNM*C00122045*K', $format, $format, $format],
        ];
    }

    /**
     * @return list<array{string, ?ParseFailureReason, ?ParseFailureReason, ?ParseFailureReason}>
     */
    private static function dinRows(): array
    {
        $format = ParseFailureReason::Format;

        return [
            ['NL*TNM*122045*0', null, null, $format],
            ['NL-TNM-122045-0', null, null, $format],
            ['NLTNM1220450', null, null, null],
            ['NL*TNM*122045', null, null, $format],
            ['NL*TNM-122045*0', null, $format, $format],
            ['NL*TNM122045*0', null, $format, $format],
        ];
    }

    /**
     * @param list<array{string, ?ParseFailureReason, ?ParseFailureReason, ?ParseFailureReason}> $rows
     *
     * @return iterable<string, array{string, string, SeparatorPolicy, ?ParseFailureReason, ?ParseFailureReason, string}>
     */
    private static function cases(string $standard, array $rows, string $rendered): iterable
    {
        foreach ($rows as [$input, $lenient, $consistent, $compact]) {
            $outcomes = [
                [SeparatorPolicy::Lenient, $lenient],
                [SeparatorPolicy::Consistent, $consistent],
                [SeparatorPolicy::Compact, $compact],
            ];
            foreach ($outcomes as [$policy, $expected]) {
                yield "{$standard} {$input} under {$policy->name}" => [$standard, $input, $policy, $expected, $lenient, $rendered];
            }
        }
    }

    private function of(string $standard, string $input, SeparatorPolicy $policy): AbstractContractId
    {
        return match ($standard) {
            'ISO' => ContractIdIso::of($input, $policy),
            'EMI3' => ContractIdEmi3::of($input, $policy),
            default => ContractIdDin::of($input, $policy),
        };
    }

    private function opt(string $standard, string $input, SeparatorPolicy $policy): ?AbstractContractId
    {
        return match ($standard) {
            'ISO' => ContractIdIso::opt($input, $policy),
            'EMI3' => ContractIdEmi3::opt($input, $policy),
            default => ContractIdDin::opt($input, $policy),
        };
    }

    private function standardName(string $standard): string
    {
        return match ($standard) {
            'ISO' => 'ISO 15118-1',
            'EMI3' => 'EMI3',
            default => 'DIN SPEC 91286',
        };
    }
}
