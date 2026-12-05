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
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * A valid identifier followed by {@code "\n"} is rejected with the reason of the part it ends.
 * {@code Matcher.matches()} already requires the whole input; the vectors are shared with every
 * port and pin the PHP fix, where a bare {@code $} also matched before a final newline (#131).
 */
class TrailingNewlineTest {
    static Stream<Arguments> trailingNewlineInputs() {
        return Stream.of(
                        new Vector("CountryCode", () -> CountryCode.of("NL\n"), ParseFailureReason.COUNTRY_CODE),
                        new Vector(
                                "PhoneCountryCode",
                                () -> PhoneCountryCode.of("+49\n"),
                                ParseFailureReason.PHONE_COUNTRY_CODE),
                        new Vector("ProviderId", () -> ProviderId.of("TNM\n"), ParseFailureReason.PROVIDER_ID),
                        new Vector("OperatorIdIso", () -> OperatorIdIso.of("TNM\n"), ParseFailureReason.OPERATOR_ID),
                        new Vector("OperatorIdDin", () -> OperatorIdDin.of("810\n"), ParseFailureReason.OPERATOR_ID),
                        new Vector("PartyId", () -> PartyId.parseStrict("NL-TNM\n"), ParseFailureReason.FORMAT),
                        new Vector(
                                "ContractId ISO",
                                () -> ContractId.parseStrict(ContractIdStandard.ISO, "NL-TNM-000122045-U\n"),
                                ParseFailureReason.FORMAT),
                        new Vector(
                                "ContractId ISO, LENIENT",
                                () -> ContractId.parseStrict(
                                        ContractIdStandard.ISO, "NL-TNM-000122045-U\n", SeparatorPolicy.LENIENT),
                                ParseFailureReason.FORMAT),
                        new Vector(
                                "ContractId EMI3",
                                () -> ContractId.parseStrict(ContractIdStandard.EMI3, "NL-TNM-C00122045-K\n"),
                                ParseFailureReason.FORMAT),
                        new Vector(
                                "ContractId EMI3, LENIENT",
                                () -> ContractId.parseStrict(
                                        ContractIdStandard.EMI3, "NL-TNM-C00122045-K\n", SeparatorPolicy.LENIENT),
                                ParseFailureReason.FORMAT),
                        new Vector(
                                "ContractId DIN",
                                () -> ContractId.parseStrict(ContractIdStandard.DIN, "NL-TNM-012204-5\n"),
                                ParseFailureReason.FORMAT),
                        new Vector(
                                "ContractId DIN, LENIENT",
                                () -> ContractId.parseStrict(
                                        ContractIdStandard.DIN, "NL-TNM-012204-5\n", SeparatorPolicy.LENIENT),
                                ParseFailureReason.FORMAT),
                        new Vector(
                                "ContractId ISO from parts, instance",
                                () -> ContractId.of(ContractIdStandard.ISO, "NL", "TNM", "000122045\n"),
                                ParseFailureReason.INSTANCE),
                        new Vector(
                                "EvseIdIso",
                                () -> EvseIdIso.parseStrict("NL*TNM*E840\n"),
                                ParseFailureReason.POWER_OUTLET_ID),
                        new Vector(
                                "EvseIdDin",
                                () -> EvseIdDin.parseStrict("+49*810*000\n"),
                                ParseFailureReason.POWER_OUTLET_ID),
                        new Vector(
                                "EvseId, ISO shape",
                                () -> EvseId.parseStrict("NL*TNM*E840\n"),
                                ParseFailureReason.POWER_OUTLET_ID),
                        new Vector(
                                "EvseId, DIN shape",
                                () -> EvseId.parseStrict("+49*810*000\n"),
                                ParseFailureReason.POWER_OUTLET_ID),
                        new Vector(
                                "EvseId from parts, ISO outlet",
                                () -> EvseId.of("NL", "TNM", "840\n"),
                                ParseFailureReason.POWER_OUTLET_ID),
                        new Vector(
                                "EvseId from parts, DIN outlet",
                                () -> EvseId.of("+49", "810", "000\n"),
                                ParseFailureReason.POWER_OUTLET_ID),
                        new Vector(
                                "EvseIdDin, newline ending the country segment",
                                () -> EvseIdDin.parseStrict("+4981\n*810*000"),
                                ParseFailureReason.PHONE_COUNTRY_CODE),
                        new Vector(
                                "EvseIdDin, newline ending the operator segment",
                                () -> EvseIdDin.parseStrict("+49*8100001\n*000"),
                                ParseFailureReason.OPERATOR_ID),
                        new Vector(
                                "CheckDigitIso",
                                () -> CheckDigitIso.compute("NLTNM00012204\n"),
                                ParseFailureReason.FORMAT),
                        new Vector(
                                "CheckDigitDin",
                                () -> CheckDigitDin.compute("NLTNM01220\n"),
                                ParseFailureReason.FORMAT))
                .map(v -> Arguments.of(Named.of(v.name(), v)));
    }

    record Vector(String name, ThrowingCallable strict, ParseFailureReason reason) {}

    @ParameterizedTest
    @MethodSource("trailingNewlineInputs")
    void rejectsAValidIdentifierFollowedByANewline(Vector vector) {
        var thrown = catchThrowableOfType(ValidationException.class, vector.strict());
        assertThat(thrown).isNotNull();
        assertThat(thrown.reason()).isEqualTo(vector.reason());
    }
}
