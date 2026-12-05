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

import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ContractIdSeparatorPolicyTest {
    private static final @Nullable ParseFailureReason OK = null;
    private static final ParseFailureReason FORMAT = ParseFailureReason.FORMAT;
    private static final ParseFailureReason CHECK_DIGIT = ParseFailureReason.CHECK_DIGIT;

    /** One row of the shared cross-port matrix (#127): the outcome under LENIENT, CONSISTENT, COMPACT. */
    private record Row(
            String input,
            @Nullable ParseFailureReason lenient,
            @Nullable ParseFailureReason consistent,
            @Nullable ParseFailureReason compact) {
        @Nullable ParseFailureReason expected(SeparatorPolicy policy) {
            return switch (policy) {
                case LENIENT -> lenient;
                case CONSISTENT -> consistent;
                case COMPACT -> compact;
            };
        }
    }

    // The ISO and EMI3 rows apply to both standards.
    private static final List<Row> ISO_AND_EMI3 = List.of(
            new Row("NL-TNM-C00122045-K", OK, OK, FORMAT),
            new Row("NLTNMC00122045K", OK, OK, OK),
            new Row("NLTNMC00122045", OK, OK, OK),
            new Row("NL-TNM-C00122045", OK, OK, FORMAT),
            new Row("nl-tnm-c00122045-k", OK, OK, FORMAT),
            new Row("NL-TNM-C00122045K", OK, FORMAT, FORMAT),
            new Row("NL-TNMC00122045-K", OK, FORMAT, FORMAT),
            new Row("NLTNMC00122045-K", OK, FORMAT, FORMAT),
            new Row("NL-TNMC00122045K", OK, FORMAT, FORMAT),
            new Row("NLTNM-C00122045", OK, FORMAT, FORMAT),
            new Row("NL-TNMC00122045X", CHECK_DIGIT, FORMAT, FORMAT),
            new Row("NL-TNM-C00122045-X", CHECK_DIGIT, CHECK_DIGIT, FORMAT),
            new Row("NL-TNM-C00122045-", FORMAT, FORMAT, FORMAT),
            new Row("NL*TNM*C00122045*K", FORMAT, FORMAT, FORMAT));

    private static final List<Row> DIN = List.of(
            new Row("NL*TNM*122045*0", OK, OK, FORMAT),
            new Row("NL-TNM-122045-0", OK, OK, FORMAT),
            new Row("NLTNM1220450", OK, OK, OK),
            new Row("NL*TNM*122045", OK, OK, FORMAT),
            new Row("NL*TNM-122045*0", OK, FORMAT, FORMAT),
            new Row("NL*TNM122045*0", OK, FORMAT, FORMAT));

    static Stream<Arguments> vectors() {
        return Stream.of(
                        cases(ContractIdStandard.ISO, ISO_AND_EMI3, "NL-TNM-C00122045-K"),
                        cases(ContractIdStandard.EMI3, ISO_AND_EMI3, "NL-TNM-C00122045-K"),
                        cases(ContractIdStandard.DIN, DIN, "NL-TNM-122045-0"))
                .flatMap(s -> s);
    }

    private static Stream<Arguments> cases(ContractIdStandard standard, List<Row> rows, String rendered) {
        return rows.stream()
                .flatMap(row -> Stream.of(SeparatorPolicy.values())
                        .map(policy -> Arguments.of(standard, row.input(), policy, row, rendered)));
    }

    @ParameterizedTest(name = "{0} {1} under {2}")
    @MethodSource("vectors")
    void followsTheSeparatorMatrix(
            ContractIdStandard standard, String input, SeparatorPolicy policy, Row row, String rendered) {
        var expected = row.expected(policy);
        if (expected == null) {
            assertThat(ContractId.parseStrict(standard, input, policy)).hasToString(rendered);
            assertThat(ContractId.parse(standard, input, policy)).hasToString(rendered);
            assertThat(ContractId.tryParse(standard, input, policy))
                    .isEqualTo(new ParseResult.Success<>(ContractId.parseStrict(standard, rendered)));
            return;
        }
        var thrown =
                catchThrowableOfType(ValidationException.class, () -> ContractId.parseStrict(standard, input, policy));
        assertThat(thrown).isNotNull();
        assertThat(thrown.reason()).isEqualTo(expected);
        assertThat(ContractId.parse(standard, input, policy)).isNull();
        assertThat(ContractId.tryParse(standard, input, policy))
                .isEqualTo(new ParseResult.Failure<>(String.valueOf(thrown.getMessage()), expected));
        if (row.lenient() != expected) {
            // Only a rejection by the policy itself carries the policy message.
            assertThat(thrown)
                    .hasMessage(input + " does not follow the " + policy + " separator policy for "
                            + standard.displayName());
        } else {
            assertThat(thrown.getMessage()).doesNotContain("separator policy");
        }
    }

    @Test
    void defaultEntryPointsApplyTheConsistentPolicy() {
        var thrown = catchThrowableOfType(
                ValidationException.class, () -> ContractId.parseStrict(ContractIdStandard.ISO, "NL-TNMC00122045K"));
        assertThat(thrown).isNotNull();
        assertThat(thrown.reason()).isEqualTo(FORMAT);
        assertThat(thrown)
                .hasMessage("NL-TNMC00122045K does not follow the CONSISTENT separator policy for "
                        + ContractIdStandard.ISO.displayName());
        assertThat(ContractId.parse(ContractIdStandard.EMI3, "NLTNMC00122045-K"))
                .isNull();
        assertThat(ContractId.tryParse(ContractIdStandard.DIN, "NL*TNM-122045*0"))
                .isEqualTo(new ParseResult.Failure<>(
                        "NL*TNM-122045*0 does not follow the CONSISTENT separator policy for "
                                + ContractIdStandard.DIN.displayName(),
                        FORMAT));

        assertThat(ContractId.parseStrict(ContractIdStandard.ISO, "NL-TNM-C00122045"))
                .hasToString("NL-TNM-C00122045-K");
        assertThat(ContractId.parse(ContractIdStandard.EMI3, "NLTNMC00122045K")).hasToString("NL-TNM-C00122045-K");
        assertThat(ContractId.tryParse(ContractIdStandard.ISO, "NL-TNM-C00122045-K"))
                .isInstanceOf(ParseResult.Success.class);
        assertThat(ContractId.tryParse(ContractIdStandard.DIN, "NL*TNM*122045*0"))
                .isInstanceOf(ParseResult.Success.class);
    }

    @Test
    void explicitLenientPolicyKeepsTheOldBehaviour() {
        assertThat(ContractId.parseStrict(ContractIdStandard.ISO, "NL-TNMC00122045K", SeparatorPolicy.LENIENT))
                .hasToString("NL-TNM-C00122045-K");
        assertThat(ContractId.parse(ContractIdStandard.EMI3, "NLTNMC00122045-K", SeparatorPolicy.LENIENT))
                .hasToString("NL-TNM-C00122045-K");
        assertThat(ContractId.tryParse(ContractIdStandard.DIN, "NL*TNM-122045*0", SeparatorPolicy.LENIENT))
                .isInstanceOf(ParseResult.Success.class);
    }

    @Test
    void nullInputBehavesLikeTheDefaultEntryPoints() {
        assertThat(ContractId.parse(ContractIdStandard.ISO, null, SeparatorPolicy.COMPACT))
                .isNull();
        assertThat(ContractId.parse(null, "NLTNMC00122045K", SeparatorPolicy.COMPACT))
                .isNull();
        assertThat(ContractId.tryParse(ContractIdStandard.ISO, null, SeparatorPolicy.COMPACT))
                .isEqualTo(ContractId.tryParse(ContractIdStandard.ISO, null));
    }

    @Test
    @SuppressWarnings("NullAway")
    void rejectsANullPolicy() {
        assertThatThrownBy(() -> ContractId.parseStrict(ContractIdStandard.ISO, "NLTNMC00122045K", null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ContractId.parse(ContractIdStandard.ISO, "NLTNMC00122045K", null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ContractId.tryParse(ContractIdStandard.ISO, "NLTNMC00122045K", null))
                .isInstanceOf(NullPointerException.class);
    }
}
