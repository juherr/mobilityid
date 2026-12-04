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

import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EvseIdTest {
    @Test
    void parsesIsoWithAndWithoutSeparators() {
        assertThat(EvseId.parse("DE*AB7*E840*6487")).isNotNull();
        assertThat(EvseId.parse("DEAB7E8406487")).isNotNull();
    }

    @Test
    void parsesIsoBoundaryAndSpecialCases() {
        assertThat(EvseId.parse("DEAB7E1")).isNotNull();
        assertThat(EvseId.parse("DE*AB7*E1234567890ABCDEFGHIJ1234567890")).isNotNull();
        assertThat(EvseId.parse("DE*DES*E*BMW*0113*2")).isNotNull();
        assertThat(EvseId.parse("DE*TNM*ETWL*HEDWIGLAUDIENRING*LS12001*0")).isNotNull();
    }

    @Test
    void parsesIsoCaseInsensitivelyIdTypeIncluded() {
        assertThat(EvseId.parse("fr*55c*e84400*svg*1")).hasToString("FR*55C*E84400*SVG*1");
        assertThat(EvseIdIso.parse("fr*55c*e84400*svg*1")).hasToString("FR*55C*E84400*SVG*1");
        assertThat(EvseId.parse("Fr*55C*e84400*SvG*1")).isEqualTo(EvseId.parse("FR*55C*E84400*SVG*1"));
        assertThat(EvseId.parse("fr55ce844001")).hasToString("FR*55C*E844001");
    }

    @Test
    void rejectsInvalidIsoStrings() {
        String tooLongOutletId = "77777777777777777777777777777777";
        assertThat(EvseId.parse("DE*AB7*E" + tooLongOutletId)).isNull();
        assertThat(EvseId.parse("NL*TNM*840*6487")).isNull();
        assertThat(EvseIdIso.parse("+49*810*000*438")).isNull();
        assertThat(EvseIdIso.parse("ZZ*TNM*840*64878")).isNull();
    }

    @Test
    void parsesDinFormat() {
        EvseIdDin evse = EvseIdDin.of("+49", "810", "000*438");
        assertThat(EvseIdDin.parse("+49*810*000*438")).isEqualTo(evse);
        assertThat(EvseId.parse("+49*810*000*438")).isNotNull();
        assertThat(evse.countryCode()).isEqualTo(PhoneCountryCode.of("+49"));
        assertThat(evse.operatorId()).isEqualTo(OperatorIdDin.of("810"));
        assertThat(evse.powerOutletId()).isEqualTo("000*438");
    }

    @Test
    void parsesDinBoundaryAndValidationCases() {
        assertThat(EvseId.parse("+49*810*1")).isNotNull();
        assertThat(EvseId.parse("+49*810*12345678901234567890123456789012")).isNotNull();
        assertThat(EvseId.parse("+49*810*123456789012345678901234567890123")).isNull();
        assertThat(EvseId.parse("+49*AB7*840*6487")).isNull();
        assertThat(EvseId.parse("+49*645*E840*6487")).isNull();
        assertThat(EvseIdDin.parse("DE*AB7*E840*6487")).isNull();
        assertThat(EvseIdIso.parse("+4A*810*000*438")).isNull();
        assertThat(EvseId.parse("+49*810548*1234567890")).isNotNull();

        assertThat(EvseId.parse("+49*810*000*438")).isEqualTo(EvseId.parse("49*810*000*438"));
    }

    @Test
    void buildsIsoAndDinFromFields() {
        EvseId iso = EvseId.of("NL", "TNM", "840*6487");
        EvseId din = EvseId.of("+31", "745", "840*6487");

        assertThat(iso).isInstanceOf(EvseIdIso.class);
        assertThat(iso.toString()).isEqualTo("NL*TNM*E840*6487");
        assertThat(din).isInstanceOf(EvseIdDin.class);
        assertThat(din.toString()).isEqualTo("+31*745*840*6487");
    }

    @Test
    void buildsSpecificTypesFromFields() {
        EvseIdIso iso = EvseIdIso.of("NL", "TNM", "E840*6487");
        EvseIdDin din = EvseIdDin.of("+31", "745", "840*6487");

        assertThat(iso.countryCode()).isEqualTo(CountryCode.of("NL"));
        assertThat(iso.operatorId()).isEqualTo(OperatorIdIso.of("TNM"));
        assertThat(iso.powerOutletId()).isEqualTo("E840*6487");
        assertThat(iso.toString()).isEqualTo("NL*TNM*EE840*6487");

        assertThat(din.countryCode()).isEqualTo(PhoneCountryCode.of("+31"));
        assertThat(din.operatorId()).isEqualTo(OperatorIdDin.of("745"));
        assertThat(din.powerOutletId()).isEqualTo("840*6487");
    }

    @Test
    void parseReturnsNullForNullInput() {
        assertThat(EvseId.parse(null)).isNull();
        assertThat(EvseIdIso.parse(null)).isNull();
        assertThat(EvseIdDin.parse(null)).isNull();
    }

    @Test
    void rejectsWrongTypeCombinationsAndMixedFormats() {
        assertThatThrownBy(() -> EvseIdDin.of("NL", "TNM", "840*6487")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EvseIdIso.of("+31", "745", "840*6487")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EvseId.of("+31", "ABC", "840*6487")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EvseId.of("+31", "745", "E840*6487")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EvseId.of("+31", "745", "840*6487E")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidFieldLengths() {
        assertThatThrownBy(() -> EvseId.of("A", "TNM", "000122045")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EvseId.of("NL", "TNMN", "000722345")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EvseId.of("NL", "T|M", "000122045")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsCountryCodeWithAndWithoutPlusSignFromParts() {
        assertThat(EvseId.of("+31", "745", "840*6487")).isEqualTo(EvseId.of("31", "745", "840*6487"));
    }

    @Test
    void rendersCanonicalAndCompactForms() {
        EvseIdIso iso = (EvseIdIso) EvseId.of("NL", "TNM", "840*6487");
        assertThat(iso.toString()).isEqualTo("NL*TNM*E840*6487");
        assertThat(iso.toCompactString()).isEqualTo("NLTNME8406487");
        assertThat(EvseId.of("+31", "745", "840*6487").toString()).isEqualTo("+31*745*840*6487");
        assertThat(EvseId.parse("+31*745*840*6487")).hasToString("+31*745*840*6487");
    }

    @Test
    void isCaseInsensitive() {
        assertThat(EvseId.of("Nl", "tnM", "E000122045")).isEqualTo(EvseId.of("NL", "TNM", "E000122045"));
    }

    @Test
    void exposesOperatorPartyId() {
        assertThat(EvseIdIso.of("NL", "TNM", "000122045").partyId()).isEqualTo(PartyId.parse("NLTNM"));
    }

    // The first E after the operator is the id type; a power outlet id may itself start with E,
    // so a doubled E names a different EVSE (#108).
    @ParameterizedTest
    @CsvSource({
        "IE*EPO*EEP7057*1, EP7057*1, IEEPOEEP70571",
        "IE*EPO*EP7057*1, P7057*1, IEEPOEP70571",
        "FR*55C*EEFR45360, EFR45360, FR55CEEFR45360",
        "FR*55C*EFR45360, FR45360, FR55CEFR45360",
        "IEEPOEEP70571, EP70571, IEEPOEEP70571",
        "ie*epo*eep7057*1, EP7057*1, IEEPOEEP70571"
    })
    void keepsPowerOutletIdStartingWithE(String raw, String powerOutletId, String compact) {
        assertThat(EvseIdIso.parse(raw)).isInstanceOfSatisfying(EvseIdIso.class, id -> {
            assertThat(id.powerOutletId()).isEqualTo(powerOutletId);
            assertThat(id.toCompactString()).isEqualTo(compact);
        });
        assertThat(EvseId.parse(raw)).isInstanceOfSatisfying(EvseIdIso.class, id -> {
            assertThat(id.powerOutletId()).isEqualTo(powerOutletId);
            assertThat(id.toCompactString()).isEqualTo(compact);
        });
    }

    @Test
    void keepsIdsDifferingOnlyByDoubledEApart() {
        assertThat(compact("IE*EPO*EEP7057*1")).isNotEqualTo(compact("IE*EPO*EP7057*1"));
        assertThat(compact("FR*55C*EEFR45360")).isNotEqualTo(compact("FR*55C*EFR45360"));
    }

    private static String compact(String raw) {
        return Objects.requireNonNull(EvseIdIso.parse(raw), raw).toCompactString();
    }
}
