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

import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

/** Separator policy outcome for every separator layout of a valid contract id (#127). */
class ContractIdSeparatorPolicyPropertyTest {

    /**
     * A valid id split into its parts, with the separator placed at each boundary ("" for none).
     * The boundaries are country/provider, provider/instance and, with a check digit,
     * instance/check digit.
     */
    record Layout(ContractIdStandard standard, boolean withCheckDigit, List<String> separators) {
        String input() {
            var din = standard == ContractIdStandard.DIN;
            var parts = List.of("NL", "TNM", din ? "122045" : "C00122045", din ? "0" : "K");
            var sb = new StringBuilder(parts.get(0));
            for (int i = 0; i < separators.size(); i++) {
                sb.append(separators.get(i)).append(parts.get(i + 1));
            }
            return sb.toString();
        }

        String canonical() {
            return standard == ContractIdStandard.DIN ? "NL-TNM-122045-0" : "NL-TNM-C00122045-K";
        }

        boolean accepts(SeparatorPolicy policy) {
            var noneAnywhere = separators.stream().allMatch(String::isEmpty);
            var sameEverywhere = separators.stream().distinct().count() == 1;
            return switch (policy) {
                case LENIENT -> true;
                case COMPACT -> noneAnywhere;
                case CONSISTENT -> noneAnywhere || sameEverywhere;
            };
        }
    }

    @Provide
    Arbitrary<Layout> layouts() {
        return Combinators.combine(Arbitraries.of(ContractIdStandard.class), Arbitraries.of(true, false))
                .flatAs((standard, withCheckDigit) -> {
                    Arbitrary<String> separator =
                            standard == ContractIdStandard.DIN ? Arbitraries.of("", "-", "*") : Arbitraries.of("", "-");
                    return separator
                            .list()
                            .ofSize(withCheckDigit ? 3 : 2)
                            .map(separators -> new Layout(standard, withCheckDigit, separators));
                });
    }

    @Property
    void policyDecidesFromTheSeparatorLayout(@ForAll("layouts") Layout layout, @ForAll SeparatorPolicy policy) {
        var input = layout.input();
        if (layout.accepts(policy)) {
            assertThat(ContractId.parseStrict(layout.standard(), input, policy).toString())
                    .isEqualTo(layout.canonical());
        } else {
            assertThat(ContractId.tryParse(layout.standard(), input, policy))
                    .isInstanceOfSatisfying(
                            ParseResult.Failure.class,
                            failure -> assertThat(failure.reason()).isEqualTo(ParseFailureReason.FORMAT));
            assertThatThrownBy(() -> ContractId.parseStrict(layout.standard(), input, policy))
                    .isInstanceOf(ValidationException.class);
        }
    }
}
