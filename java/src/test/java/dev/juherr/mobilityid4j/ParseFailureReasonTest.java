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

import static dev.juherr.mobilityid4j.ParseFailureReason.CHECK_DIGIT;
import static dev.juherr.mobilityid4j.ParseFailureReason.COUNTRY_CODE;
import static dev.juherr.mobilityid4j.ParseFailureReason.FORMAT;
import static dev.juherr.mobilityid4j.ParseFailureReason.ID_TYPE;
import static dev.juherr.mobilityid4j.ParseFailureReason.OPERATOR_ID;
import static dev.juherr.mobilityid4j.ParseFailureReason.PHONE_COUNTRY_CODE;
import static dev.juherr.mobilityid4j.ParseFailureReason.POWER_OUTLET_ID;
import static dev.juherr.mobilityid4j.ParseFailureReason.PROVIDER_ID;
import static dev.juherr.mobilityid4j.ParseFailureReason.UNCONVERTIBLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/** Reason vectors shared with the TypeScript reference ({@code ts/test/try-parse.test.ts}). */
class ParseFailureReasonTest {
    private static final String SEVENS = "7".repeat(32);
    private static final String COUNTRY_MESSAGE = "Country Code must be valid according to ISO 3166-1 alpha-2";

    @Test
    void codesAreTheStableStrings() {
        assertThat(Arrays.stream(ParseFailureReason.values()).map(ParseFailureReason::code))
                .containsExactly(
                        "format",
                        "country-code",
                        "phone-country-code",
                        "provider-id",
                        "operator-id",
                        "id-type",
                        "power-outlet-id",
                        "instance",
                        "check-digit",
                        "unconvertible");
    }

    static Stream<Arguments> isoVectors() {
        return Stream.of(
                Arguments.of("FR*DEMO*E1", OPERATOR_ID),
                Arguments.of("NL*TNM*840*6487", ID_TYPE),
                Arguments.of("ZZ*TNM*E840", COUNTRY_CODE),
                Arguments.of("F1*TNM*E840", COUNTRY_CODE),
                Arguments.of("ZZ*TNM*840", COUNTRY_CODE),
                Arguments.of("NL*TNM*E", POWER_OUTLET_ID),
                Arguments.of("NL*TNM*E" + SEVENS, POWER_OUTLET_ID),
                Arguments.of("NL*TNM*E84é", POWER_OUTLET_ID),
                Arguments.of("NLDEMOE1", FORMAT),
                Arguments.of("NL*TNM", FORMAT),
                Arguments.of("NLTNM*E84é", FORMAT),
                Arguments.of("DEAB7E840*6487*1é", FORMAT),
                Arguments.of("NL*TNME" + SEVENS + "*1", FORMAT),
                Arguments.of("", FORMAT));
    }

    @ParameterizedTest(name = "ISO EVSE {0} -> {1}")
    @MethodSource("isoVectors")
    void diagnosesIsoEvseIds(String raw, ParseFailureReason reason) {
        assertThat(EvseParseFailure.iso(raw))
                .extracting(EvseParseFailure::reason)
                .isEqualTo(reason);
    }

    @ParameterizedTest(name = "DIN EVSE {0} -> {1}")
    @CsvSource({
        "+4A*810*000, PHONE_COUNTRY_CODE",
        "+49*AB7*840, OPERATOR_ID",
        "+49*810*00A, POWER_OUTLET_ID",
        "+49810000, FORMAT",
        "+49810*000*00A, FORMAT",
        "+49*8100001*438, FORMAT"
    })
    void diagnosesDinEvseIds(String raw, ParseFailureReason reason) {
        assertThat(EvseParseFailure.din(raw))
                .extracting(EvseParseFailure::reason)
                .isEqualTo(reason);
    }

    @ParameterizedTest(name = "EVSE {0} -> {1}")
    @CsvSource({
        "DEAB7E840*6487*1é, FORMAT",
        "+49810*000*00A, FORMAT",
        "*NL*TNM*E840, FORMAT",
        "FR*DEMO*E1, OPERATOR_ID",
        "NL*TNM*840*6487, ID_TYPE",
        "+49*AB7*840, OPERATOR_ID",
        "49*810*00A, POWER_OUTLET_ID"
    })
    void diagnosesGenericEvseIds(String raw, ParseFailureReason reason) {
        assertThat(EvseParseFailure.any(raw))
                .extracting(EvseParseFailure::reason)
                .isEqualTo(reason);
    }

    @Test
    void validEvseIdsHaveNoDiagnosis() {
        assertThat(EvseParseFailure.iso("DE*AB7*E840*6487")).isNull();
        assertThat(EvseParseFailure.din("+49*810*000*438")).isNull();
        assertThat(EvseParseFailure.any("+49*810*000*438")).isNull();
        assertThat(EvseParseFailure.any("DE*AB7*E840*6487")).isNull();
    }

    @Test
    void evseDiagnosisMessages() {
        assertThat(EvseParseFailure.iso("ZZ*TNM*E840"))
                .extracting(EvseParseFailure::message)
                .isEqualTo(COUNTRY_MESSAGE);
        assertThat(EvseParseFailure.iso("NL*TNM*840*6487"))
                .extracting(EvseParseFailure::message)
                .isEqualTo("Invalid ISO EVSE ID: NL*TNM*840*6487");
        assertThat(EvseParseFailure.din("+49*AB7*840"))
                .extracting(EvseParseFailure::message)
                .isEqualTo("Invalid DIN EVSE ID: +49*AB7*840");
        assertThat(EvseParseFailure.any("NL*TNM*840*6487"))
                .extracting(EvseParseFailure::message)
                .isEqualTo("Invalid EVSE ID: NL*TNM*840*6487 (ISO: Invalid ISO EVSE ID: NL*TNM*840*6487;"
                        + " DIN: Invalid DIN EVSE ID: NL*TNM*840*6487)");
    }

    static Stream<Arguments> strictVectors() {
        return Stream.of(
                strict("CountryCode ZZ", () -> CountryCode.of("ZZ"), COUNTRY_CODE),
                strict("CountryCode N", () -> CountryCode.of("N"), COUNTRY_CODE),
                strict("PhoneCountryCode +4A", () -> PhoneCountryCode.of("+4A"), PHONE_COUNTRY_CODE),
                strict("ProviderId T|M", () -> ProviderId.of("T|M"), PROVIDER_ID),
                strict("OperatorIdIso ABCD", () -> OperatorIdIso.of("ABCD"), OPERATOR_ID),
                strict("OperatorIdDin 12A", () -> OperatorIdDin.of("12A"), OPERATOR_ID),
                strict("PartyId party code", () -> new PartyId(CountryCode.of("NL"), "T|M"), PROVIDER_ID),
                strict(
                        "ContractId ISO check digit",
                        () -> ContractId.parseStrict(ContractIdStandard.ISO, "NL-TNM-000122045-X"),
                        CHECK_DIGIT),
                strict(
                        "ContractId ISO country",
                        () -> ContractId.parseStrict(ContractIdStandard.ISO, "ZZ-TNM-000122045"),
                        COUNTRY_CODE),
                strict(
                        "ContractId DIN format",
                        () -> ContractId.parseStrict(ContractIdStandard.DIN, "NL-TNM-00012"),
                        FORMAT),
                strict(
                        "ContractId provider",
                        () -> ContractId.of(ContractIdStandard.ISO, "NL", "T|M", "000122045"),
                        PROVIDER_ID),
                strict(
                        "ContractId instance",
                        () -> ContractId.of(ContractIdStandard.ISO, "NL", "TNM", "0001"),
                        ParseFailureReason.INSTANCE),
                strict("EvseId.of country", () -> EvseId.of("ZZ", "TNM", "840"), COUNTRY_CODE),
                strict("EvseId.of operator", () -> EvseId.of("NL", "DEMO", "840"), OPERATOR_ID),
                strict("EvseId.of outlet", () -> EvseId.of("NL", "TNM", "84é"), POWER_OUTLET_ID),
                strict("EvseId.of DIN wins", () -> EvseId.of("+49", "AB7", "840"), OPERATOR_ID),
                strict("EvseIdIso.of operator", () -> EvseIdIso.of("NL", "DEMO", "840"), OPERATOR_ID),
                strict("EvseIdDin.of country", () -> EvseIdDin.of("+4A", "810", "000"), PHONE_COUNTRY_CODE),
                strict(
                        "EvseIdIso outlet",
                        () -> new EvseIdIso(CountryCode.of("NL"), OperatorIdIso.of("TNM"), "84é"),
                        POWER_OUTLET_ID),
                strict(
                        "EvseIdDin outlet",
                        () -> new EvseIdDin(PhoneCountryCode.of("+49"), OperatorIdDin.of("810"), "00A"),
                        POWER_OUTLET_ID),
                strict("CheckDigitIso empty", () -> CheckDigitIso.compute(""), FORMAT),
                strict("CheckDigitDin charset", () -> CheckDigitDin.compute("NL-TNM"), FORMAT));
    }

    private static Arguments strict(String name, ThrowingCallable call, ParseFailureReason reason) {
        return Arguments.of(name, call, reason);
    }

    @ParameterizedTest(name = "{0} -> {2}")
    @MethodSource("strictVectors")
    void strictFactoriesThrowTheirReason(String name, ThrowingCallable call, ParseFailureReason reason) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(
                        ValidationException.class, e -> assertThat(e.reason()).isEqualTo(reason));
    }

    @Test
    void existingMessagesAreKept() {
        assertThatThrownBy(() -> ContractId.parseStrict(ContractIdStandard.ISO, "NL-TNM-000122045-X"))
                .hasMessage("Given check digit 'X' is not equal to computed 'U'");
        assertThatThrownBy(() -> ContractId.parseStrict(ContractIdStandard.DIN, "NL-TNM-00012"))
                .hasMessage("NL-TNM-00012 is not a valid Contract Id for DIN SPEC 91286");
        assertThatThrownBy(() -> EvseId.of("+49", "AB7", "840")).hasMessage("Invalid operatorId for DIN format");
    }

    static Stream<Arguments> conversionVectors() {
        return Stream.of(
                Arguments.of(ContractId.of(ContractIdStandard.EMI3, "NL", "TNM", "C10122045"), ContractIdStandard.DIN),
                Arguments.of(
                        ContractId.parseStrict(ContractIdStandard.ISO, "NL-TNM-000122045-U"), ContractIdStandard.EMI3),
                Arguments.of(
                        ContractId.parseStrict(ContractIdStandard.ISO, "NL-TNM-C00122045-K"), ContractIdStandard.EMI3),
                Arguments.of(
                        ContractId.parseStrict(ContractIdStandard.ISO, "NL-TNM-C00122045-K"), ContractIdStandard.DIN));
    }

    @ParameterizedTest(name = "{0} -> {1} is unconvertible")
    @MethodSource("conversionVectors")
    void conversionsFailAsUnconvertible(ContractId id, ContractIdStandard target) {
        assertThatThrownBy(() -> id.convertTo(target))
                .isInstanceOfSatisfying(
                        ContractIdConversionException.class,
                        e -> assertThat(e.reason()).isEqualTo(UNCONVERTIBLE));
    }

    @Test
    void isoToEmi3KeepsItsMessage() {
        var iso = ContractId.parseStrict(ContractIdStandard.ISO, "NL-TNM-000122045-U");
        assertThatThrownBy(() -> iso.convertTo(ContractIdStandard.EMI3))
                .hasMessage("Direct conversion from ISO to EMI3 is not supported");
    }
}
