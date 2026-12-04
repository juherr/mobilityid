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
package dev.juherr.mobilityid4j;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.juherr.mobilityid4j.interpolators.MobilityIdParsers;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Vectors shared with the TypeScript reference ({@code ts/test/try-parse.test.ts}): every family is
 * reached through its strict, tolerant and {@code tryParse} entry points and through {@link
 * MobilityIdParsers}, which must all agree.
 */
class TryParseTest {
    /** The four public entry points of one identifier family. */
    record Family(
            String name,
            Function<String, Object> strict,
            Function<String, @Nullable Object> tolerant,
            Function<String, ParseResult<?>> tryParse,
            Function<String, ParseResult<?>> parserTryParse) {
        Named<Family> named() {
            return Named.of(name, this);
        }
    }

    static final Family COUNTRY_CODE = new Family(
            "CountryCode",
            CountryCode::of,
            CountryCode::parse,
            CountryCode::tryParse,
            MobilityIdParsers::tryParseCountryCode);
    static final Family PHONE_COUNTRY_CODE = new Family(
            "PhoneCountryCode",
            PhoneCountryCode::of,
            PhoneCountryCode::parse,
            PhoneCountryCode::tryParse,
            MobilityIdParsers::tryParsePhoneCountryCode);
    static final Family PROVIDER_ID = new Family(
            "ProviderId",
            ProviderId::of,
            ProviderId::parse,
            ProviderId::tryParse,
            MobilityIdParsers::tryParseProviderId);
    static final Family OPERATOR_ID_ISO = new Family(
            "OperatorIdIso",
            OperatorIdIso::of,
            OperatorIdIso::parse,
            OperatorIdIso::tryParse,
            MobilityIdParsers::tryParseOperatorIdIso);
    static final Family OPERATOR_ID_DIN = new Family(
            "OperatorIdDin",
            OperatorIdDin::of,
            OperatorIdDin::parse,
            OperatorIdDin::tryParse,
            MobilityIdParsers::tryParseOperatorIdDin);
    static final Family PARTY_ID = new Family(
            "PartyId", PartyId::parseStrict, PartyId::parse, PartyId::tryParse, MobilityIdParsers::tryParsePartyId);
    static final Family CONTRACT_ID_ISO = contractId(ContractIdStandard.ISO, MobilityIdParsers::tryParseContractIdIso);
    static final Family CONTRACT_ID_DIN = contractId(ContractIdStandard.DIN, MobilityIdParsers::tryParseContractIdDin);
    static final Family CONTRACT_ID_EMI3 =
            contractId(ContractIdStandard.EMI3, MobilityIdParsers::tryParseContractIdEmi3);
    static final Family EVSE_ID_ISO = new Family(
            "EvseIdIso",
            EvseIdIso::parseStrict,
            EvseIdIso::parse,
            EvseIdIso::tryParse,
            MobilityIdParsers::tryParseEvseIdIso);
    static final Family EVSE_ID_DIN = new Family(
            "EvseIdDin",
            EvseIdDin::parseStrict,
            EvseIdDin::parse,
            EvseIdDin::tryParse,
            MobilityIdParsers::tryParseEvseIdDin);
    static final Family EVSE_ID = new Family(
            "EvseId", EvseId::parseStrict, EvseId::parse, EvseId::tryParse, MobilityIdParsers::tryParseEvseId);

    private static Family contractId(ContractIdStandard standard, Function<String, ParseResult<?>> parser) {
        return new Family(
                "ContractId " + standard,
                raw -> ContractId.parseStrict(standard, raw),
                raw -> ContractId.parse(standard, raw),
                raw -> ContractId.tryParse(standard, raw),
                parser);
    }

    static Stream<Arguments> successes() {
        return Stream.of(
                arguments(COUNTRY_CODE.named(), "nl", "NL"),
                arguments(COUNTRY_CODE.named(), "NL", "NL"),
                arguments(PHONE_COUNTRY_CODE.named(), "+49", "+49"),
                arguments(PHONE_COUNTRY_CODE.named(), "+31", "+31"),
                arguments(PROVIDER_ID.named(), "tnm", "TNM"),
                arguments(PROVIDER_ID.named(), "TNM", "TNM"),
                arguments(OPERATOR_ID_ISO.named(), "ab7", "AB7"),
                arguments(OPERATOR_ID_ISO.named(), "TNM", "TNM"),
                arguments(OPERATOR_ID_DIN.named(), "810", "810"),
                arguments(OPERATOR_ID_DIN.named(), "456", "456"),
                arguments(PARTY_ID.named(), "NL*TNM", "NL-TNM"),
                arguments(PARTY_ID.named(), "NL-TNM", "NL-TNM"),
                arguments(CONTRACT_ID_ISO.named(), "NLTNM000122045", "NL-TNM-000122045-U"),
                arguments(CONTRACT_ID_ISO.named(), "NL-TNM-000722345-X", "NL-TNM-000722345-X"),
                arguments(CONTRACT_ID_DIN.named(), "NL-TNM-722345-8", "NL-TNM-722345-8"),
                arguments(CONTRACT_ID_EMI3.named(), "NL-TNM-C00722345-N", "NL-TNM-C00722345-N"),
                arguments(EVSE_ID_ISO.named(), "DE*AB7*E840*6487", "DE*AB7*E840*6487"),
                arguments(EVSE_ID_ISO.named(), "NL*TNM*E840*6487", "NL*TNM*E840*6487"),
                arguments(EVSE_ID_DIN.named(), "+49*810*000*438", "+49*810*000*438"),
                arguments(EVSE_ID.named(), "+49*810*000*438", "+49*810*000*438"),
                arguments(EVSE_ID.named(), "DE*AB7*E840*6487", "DE*AB7*E840*6487"),
                arguments(EVSE_ID.named(), "NL*TNM*E840*6487", "NL*TNM*E840*6487"));
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("successes")
    void everyEntryPointParsesTheSameValue(Family family, String raw, String expected) {
        var result = family.tryParse().apply(raw);

        assertThat(result).isInstanceOf(ParseResult.Success.class);
        var value = result.valueOrNull();
        assertThat(value).hasToString(expected);
        assertThat(family.strict().apply(raw)).isEqualTo(value);
        assertThat(family.tolerant().apply(raw)).isEqualTo(value);
        assertThat(family.parserTryParse().apply(raw)).isEqualTo(result);
    }

    @Test
    void genericEvseIdKeepsTheFormatOfItsInput() {
        assertThat(EvseId.tryParse("+49*810*000*438").valueOrNull()).isInstanceOf(EvseIdDin.class);
        assertThat(EvseId.tryParse("DE*AB7*E840*6487").valueOrNull()).isInstanceOf(EvseIdIso.class);
    }

    static Stream<Arguments> failures() {
        return Stream.of(
                arguments(COUNTRY_CODE.named(), "ZZ", ParseFailureReason.COUNTRY_CODE),
                arguments(COUNTRY_CODE.named(), "N", ParseFailureReason.COUNTRY_CODE),
                arguments(PHONE_COUNTRY_CODE.named(), "+4A", ParseFailureReason.PHONE_COUNTRY_CODE),
                arguments(PROVIDER_ID.named(), "T|M", ParseFailureReason.PROVIDER_ID),
                arguments(OPERATOR_ID_ISO.named(), "ABCD", ParseFailureReason.OPERATOR_ID),
                arguments(OPERATOR_ID_DIN.named(), "12A", ParseFailureReason.OPERATOR_ID),
                arguments(PARTY_ID.named(), "XY-TNM", ParseFailureReason.COUNTRY_CODE),
                arguments(PARTY_ID.named(), "NL", ParseFailureReason.FORMAT),
                arguments(CONTRACT_ID_ISO.named(), "NL-TNM-000122045-X", ParseFailureReason.CHECK_DIGIT),
                arguments(CONTRACT_ID_ISO.named(), "ZZ-TNM-000122045", ParseFailureReason.COUNTRY_CODE),
                arguments(CONTRACT_ID_DIN.named(), "NL-TNM-00012", ParseFailureReason.FORMAT),
                arguments(EVSE_ID_ISO.named(), "FR*DEMO*E1", ParseFailureReason.OPERATOR_ID),
                arguments(EVSE_ID_ISO.named(), "NL*TNM*840*6487", ParseFailureReason.ID_TYPE),
                arguments(EVSE_ID_ISO.named(), "ZZ*TNM*E840", ParseFailureReason.COUNTRY_CODE),
                arguments(EVSE_ID_ISO.named(), "F1*TNM*E840", ParseFailureReason.COUNTRY_CODE),
                arguments(EVSE_ID_ISO.named(), "ZZ*TNM*840", ParseFailureReason.COUNTRY_CODE),
                arguments(EVSE_ID_ISO.named(), "NL*TNM*E", ParseFailureReason.POWER_OUTLET_ID),
                arguments(EVSE_ID_ISO.named(), "NL*TNM*E" + "7".repeat(32), ParseFailureReason.POWER_OUTLET_ID),
                arguments(EVSE_ID_ISO.named(), "NL*TNM*E84é", ParseFailureReason.POWER_OUTLET_ID),
                arguments(EVSE_ID_ISO.named(), "NLDEMOE1", ParseFailureReason.FORMAT),
                arguments(EVSE_ID_ISO.named(), "NL*TNM", ParseFailureReason.FORMAT),
                arguments(EVSE_ID_ISO.named(), "NLTNM*E84é", ParseFailureReason.FORMAT),
                arguments(EVSE_ID_ISO.named(), "DEAB7E840*6487*1é", ParseFailureReason.FORMAT),
                arguments(EVSE_ID_ISO.named(), "NL*TNME" + "7".repeat(32) + "*1", ParseFailureReason.FORMAT),
                arguments(EVSE_ID_ISO.named(), "", ParseFailureReason.FORMAT),
                arguments(EVSE_ID_DIN.named(), "+4A*810*000", ParseFailureReason.PHONE_COUNTRY_CODE),
                arguments(EVSE_ID_DIN.named(), "+49*AB7*840", ParseFailureReason.OPERATOR_ID),
                arguments(EVSE_ID_DIN.named(), "+49*810*00A", ParseFailureReason.POWER_OUTLET_ID),
                arguments(EVSE_ID_DIN.named(), "+49810000", ParseFailureReason.FORMAT),
                arguments(EVSE_ID_DIN.named(), "+49810*000*00A", ParseFailureReason.FORMAT),
                arguments(EVSE_ID_DIN.named(), "+49*8100001*438", ParseFailureReason.FORMAT),
                arguments(EVSE_ID.named(), "DEAB7E840*6487*1é", ParseFailureReason.FORMAT),
                arguments(EVSE_ID.named(), "+49810*000*00A", ParseFailureReason.FORMAT),
                arguments(EVSE_ID.named(), "*NL*TNM*E840", ParseFailureReason.FORMAT),
                arguments(EVSE_ID.named(), "FR*DEMO*E1", ParseFailureReason.OPERATOR_ID),
                arguments(EVSE_ID.named(), "NL*TNM*840*6487", ParseFailureReason.ID_TYPE),
                arguments(EVSE_ID.named(), "+49*AB7*840", ParseFailureReason.OPERATOR_ID),
                arguments(EVSE_ID.named(), "49*810*00A", ParseFailureReason.POWER_OUTLET_ID));
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("failures")
    void tryParseReportsWhatTheStrictParserThrows(Family family, String raw, ParseFailureReason reason) {
        var thrown = catchThrowableOfType(
                ValidationException.class, () -> family.strict().apply(raw));

        assertThat(thrown).isNotNull();
        assertThat(thrown.reason()).isEqualTo(reason);
        assertThat(family.tryParse().apply(raw))
                .isEqualTo(new ParseResult.Failure<>(String.valueOf(thrown.getMessage()), reason));
        assertThat(family.parserTryParse().apply(raw))
                .isEqualTo(family.tryParse().apply(raw));
        assertThat(family.tolerant().apply(raw)).isNull();
    }

    static Stream<Arguments> messages() {
        return Stream.of(
                arguments(
                        CONTRACT_ID_ISO.named(),
                        "NL-TNM-000122045-X",
                        "Given check digit 'X' is not equal to computed 'U'"),
                arguments(
                        CONTRACT_ID_DIN.named(),
                        "NL-TNM-00012",
                        "NL-TNM-00012 is not a valid Contract Id for DIN SPEC 91286"),
                arguments(
                        EVSE_ID_ISO.named(),
                        "ZZ*TNM*E840",
                        "Country Code must be valid according to ISO 3166-1 alpha-2"),
                arguments(EVSE_ID_ISO.named(), "NL*TNM*840*6487", "Invalid ISO EVSE ID: NL*TNM*840*6487"),
                arguments(EVSE_ID_DIN.named(), "+49*AB7*840", "Invalid DIN EVSE ID: +49*AB7*840"),
                arguments(
                        EVSE_ID.named(),
                        "NL*TNM*840*6487",
                        "Invalid EVSE ID: NL*TNM*840*6487 (ISO: Invalid ISO EVSE ID: NL*TNM*840*6487;"
                                + " DIN: Invalid DIN EVSE ID: NL*TNM*840*6487)"),
                arguments(PARTY_ID.named(), "NL", "Invalid party ID: NL"));
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("messages")
    void failuresCarryTheStrictMessage(Family family, String raw, String message) {
        assertThat(family.tryParse().apply(raw))
                .isInstanceOfSatisfying(
                        ParseResult.Failure.class,
                        failure -> assertThat(failure.error()).isEqualTo(message));
        assertThatThrownBy(() -> family.strict().apply(raw))
                .isInstanceOf(ValidationException.class)
                .hasMessage(message);
    }

    @Test
    void nullIsAFormatFailure() {
        var expected = new ParseResult.Failure<>("Input must not be null", ParseFailureReason.FORMAT);

        assertThat(CountryCode.tryParse(null)).isEqualTo(expected);
        assertThat(ContractId.tryParse(ContractIdStandard.ISO, null)).isEqualTo(expected);
        assertThat(EvseId.tryParse(null)).isEqualTo(expected);
    }

    @Test
    void valueOrNullCollapsesToTheTolerantContract() {
        assertThat(CountryCode.tryParse("NL").valueOrNull()).isEqualTo(CountryCode.of("NL"));
        assertThat(CountryCode.tryParse("ZZ").valueOrNull()).isNull();
    }

    @Test
    void resultsAreAClosedSetOfRecords() {
        assertThat(describe(CountryCode.tryParse("NL"))).isEqualTo("ok NL");
        assertThat(describe(EvseId.tryParse("FR*DEMO*E1"))).isEqualTo("operator-id");
    }

    // No default branch: this only compiles while ParseResult stays sealed to Success and Failure.
    private static String describe(ParseResult<?> result) {
        return switch (result) {
            case ParseResult.Success<?> success -> "ok " + success.value();
            case ParseResult.Failure<?> failure -> failure.reason().code();
        };
    }

    @Test
    void onlyValidationExceptionsBecomeFailures() {
        var invalid = new ValidationException("invalid", ParseFailureReason.INSTANCE);
        assertThat(ParseAttempt.attempt("x", raw -> {
                    throw invalid;
                }))
                .isEqualTo(new ParseResult.Failure<>("invalid", ParseFailureReason.INSTANCE));

        var programmingError = new IllegalArgumentException("bug");
        assertThatThrownBy(() -> ParseAttempt.attempt("x", raw -> {
                    throw programmingError;
                }))
                .isSameAs(programmingError);
        var conversion = new ContractIdConversionException("not convertible");
        assertThatThrownBy(() -> ParseAttempt.attempt("x", raw -> {
                    throw conversion;
                }))
                .isSameAs(conversion);
    }
}
