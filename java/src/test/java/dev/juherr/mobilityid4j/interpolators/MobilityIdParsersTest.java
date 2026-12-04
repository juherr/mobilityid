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
package dev.juherr.mobilityid4j.interpolators;

import static org.assertj.core.api.Assertions.assertThat;

import dev.juherr.mobilityid4j.EvseIdIso;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MobilityIdParsersTest {
    @Test
    void parsesMainTypes() {
        assertThat(MobilityIdParsers.parseContractIdIso("NL-TNM-000722345-X")).isNotNull();
        assertThat(MobilityIdParsers.parseContractIdDin("NL-TNM-722345-8")).isNotNull();
        assertThat(MobilityIdParsers.parseContractIdEmi3("NL-TNM-C00722345-N")).isNotNull();
        assertThat(MobilityIdParsers.parseEvseId("NL*TNM*E840*6487")).isNotNull();
        assertThat(MobilityIdParsers.parseEvseIdIso("NL*TNM*E840*6487")).isNotNull();
        assertThat(MobilityIdParsers.parseEvseIdDin("+49*810*000*438")).isNotNull();
        assertThat(MobilityIdParsers.parseProviderId("ABC")).isNotNull();
        assertThat(MobilityIdParsers.parseCountryCode("NL")).isNotNull();
        assertThat(MobilityIdParsers.parsePhoneCountryCode("+31")).isNotNull();
        assertThat(MobilityIdParsers.parseOperatorIdIso("TNM")).isNotNull();
        assertThat(MobilityIdParsers.parseOperatorIdDin("456")).isNotNull();
        assertThat(MobilityIdParsers.parsePartyId("NL-TNM")).isNotNull();
    }

    // A power outlet id may itself start with E: a doubled E names a different EVSE (#108).
    @ParameterizedTest
    @CsvSource({
        "IE*EPO*EEP7057*1, IEEPOEEP70571",
        "IE*EPO*EP7057*1, IEEPOEP70571",
        "FR*55C*EEFR45360, FR55CEEFR45360",
        "FR*55C*EFR45360, FR55CEFR45360",
        "IEEPOEEP70571, IEEPOEEP70571",
        "ie*epo*eep7057*1, IEEPOEEP70571"
    })
    void keepsPowerOutletIdStartingWithE(String raw, String compact) {
        assertThat(MobilityIdParsers.parseEvseId(raw))
                .isInstanceOfSatisfying(
                        EvseIdIso.class, id -> assertThat(id.toCompactString()).isEqualTo(compact));
        assertThat(MobilityIdParsers.parseEvseIdIso(raw))
                .isInstanceOfSatisfying(
                        EvseIdIso.class, id -> assertThat(id.toCompactString()).isEqualTo(compact));
    }
}
