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

package mobilityid

import "testing"

// A valid identifier followed by "\n" is rejected with the reason of the part it ends. Go's `$`
// without the `m` flag only matches at the end of the input; the vectors are shared with every
// port and pin the PHP fix, where a bare `$` also matched before a final newline (#131).
func TestTrailingNewlineIsRejected(t *testing.T) {
	assertReasons(t, []reasonCase{
		{name: "country code", err: errOf(NewCountryCode("NL\n")), want: ReasonCountryCode},
		{name: "phone country code", err: errOf(NewPhoneCountryCode("+49\n")), want: ReasonPhoneCountryCode},
		{name: "provider id", err: errOf(NewProviderID("TNM\n")), want: ReasonProviderID},
		{name: "ISO operator id", err: errOf(NewOperatorIDISO("TNM\n")), want: ReasonOperatorID},
		{name: "DIN operator id", err: errOf(NewOperatorIDDIN("810\n")), want: ReasonOperatorID},
		{name: "party id", err: errOf(NewPartyID("NL-TNM\n")), want: ReasonFormat},
		{name: "ISO contract id", err: errOf(NewContractID("NL-TNM-000122045-U\n", ContractIDStandardISO)), want: ReasonFormat},
		{name: "ISO contract id, lenient", err: errOf(NewContractIDWithSeparatorPolicy(
			"NL-TNM-000122045-U\n", ContractIDStandardISO, SeparatorPolicyLenient)), want: ReasonFormat},
		{name: "EMI3 contract id", err: errOf(NewContractID("NL-TNM-C00122045-K\n", ContractIDStandardEMI3)), want: ReasonFormat},
		{name: "EMI3 contract id, lenient", err: errOf(NewContractIDWithSeparatorPolicy(
			"NL-TNM-C00122045-K\n", ContractIDStandardEMI3, SeparatorPolicyLenient)), want: ReasonFormat},
		{name: "DIN contract id", err: errOf(NewContractID("NL-TNM-012204-5\n", ContractIDStandardDIN)), want: ReasonFormat},
		{name: "DIN contract id, lenient", err: errOf(NewContractIDWithSeparatorPolicy(
			"NL-TNM-012204-5\n", ContractIDStandardDIN, SeparatorPolicyLenient)), want: ReasonFormat},
		{name: "ISO EVSE id", err: errOf(NewEvseIDISO("NL*TNM*E840\n")), want: ReasonPowerOutletID},
		{name: "DIN EVSE id", err: errOf(NewEvseIDDIN("+49*810*000\n")), want: ReasonPowerOutletID},
		{name: "EVSE id, ISO shape", err: errOf(NewEvseID("NL*TNM*E840\n")), want: ReasonPowerOutletID},
		{name: "EVSE id, DIN shape", err: errOf(NewEvseID("+49*810*000\n")), want: ReasonPowerOutletID},
		{name: "EVSE id from parts, ISO outlet", err: errOf(NewEvseIDFromParts("NL", "TNM", "840\n")), want: ReasonPowerOutletID},
		{name: "EVSE id from parts, DIN outlet", err: errOf(NewEvseIDFromParts("+49", "810", "000\n")), want: ReasonPowerOutletID},
		// A newline ending an overlong digit run is not a digit run: the segment is named.
		{name: "DIN EVSE id, country segment", err: errOf(NewEvseIDDIN("+4981\n*810*000")), want: ReasonPhoneCountryCode},
		{name: "DIN EVSE id, operator segment", err: errOf(NewEvseIDDIN("+49*8100001\n*000")), want: ReasonOperatorID},
		{name: "ISO check digit", err: errOf(CalculateISO7064Mod37_2("NLTNM00012204\n")), want: ReasonFormat},
		{name: "DIN check digit", err: errOf(CalculateDIN7064ModXY("NLTNM01220\n")), want: ReasonFormat},
	})
}
