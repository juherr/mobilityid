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

import (
	"errors"
	"strings"
	"testing"
)

// reasonCase is one failure vector of ts/test/try-parse.test.ts: the reason is read with
// errors.As on the error the public function returned, so a composite error that forgets its
// own *ParseError would surface the reason of a wrapped cause instead.
type reasonCase struct {
	name string
	err  error
	want Reason
}

func assertReasons(t *testing.T, tests []reasonCase) {
	t.Helper()
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			if tt.err == nil {
				t.Fatal("expected an error")
			}
			var pe *ParseError
			if !errors.As(tt.err, &pe) {
				t.Fatalf("errors.As(%q, *ParseError) = false", tt.err)
			}
			if pe.Reason != tt.want {
				t.Errorf("reason of %q = %q, want %q", tt.err, pe.Reason, tt.want)
			}
			if pe.Error() != tt.err.Error() {
				t.Errorf("ParseError message %q differs from the returned error %q", pe.Error(), tt.err)
			}
		})
	}
}

func TestReasonCodes(t *testing.T) {
	codes := map[Reason]string{
		ReasonFormat:           "format",
		ReasonCountryCode:      "country-code",
		ReasonPhoneCountryCode: "phone-country-code",
		ReasonProviderID:       "provider-id",
		ReasonOperatorID:       "operator-id",
		ReasonIDType:           "id-type",
		ReasonPowerOutletID:    "power-outlet-id",
		ReasonInstance:         "instance",
		ReasonCheckDigit:       "check-digit",
		ReasonUnconvertible:    "unconvertible",
	}
	if len(codes) != 10 {
		t.Fatalf("expected 10 distinct reasons, got %d", len(codes))
	}
	for reason, want := range codes {
		if string(reason) != want {
			t.Errorf("Reason %q, want %q", reason, want)
		}
	}
}

func TestReasonComponents(t *testing.T) {
	assertReasons(t, []reasonCase{
		{"country code unknown", errOf(NewCountryCode("ZZ")), ReasonCountryCode},
		{"country code too short", errOf(NewCountryCode("N")), ReasonCountryCode},
		{"phone country code", errOf(ParsePhoneCountryCode("+4A")), ReasonPhoneCountryCode},
		{"provider id", errOf(ParseProviderID("T|M")), ReasonProviderID},
		{"operator id iso", errOf(ParseOperatorIDISO("ABCD")), ReasonOperatorID},
		{"operator id din", errOf(ParseOperatorIDDIN("12A")), ReasonOperatorID},
		{"party id unknown country", errOf(ParsePartyID("XY-TNM")), ReasonCountryCode},
		{"party id format", errOf(ParsePartyID("NL")), ReasonFormat},
		{"check digit iso empty input", errOf(CalculateISO7064Mod37_2("")), ReasonFormat},
		{"check digit din bad character", errOf(CalculateDIN7064ModXY("NLTNM12204*")), ReasonFormat},
	})
}

func TestReasonText(t *testing.T) {
	var cc CountryCode
	var eid EvseID
	assertReasons(t, []reasonCase{
		{"country code unmarshal", cc.UnmarshalText([]byte("ZZ")), ReasonCountryCode},
		{"evse id unmarshal", eid.UnmarshalText([]byte("+49*AB7*840")), ReasonOperatorID},
	})
}

func TestReasonContractID(t *testing.T) {
	assertReasons(t, []reasonCase{
		{"iso check digit", errOf(ParseISOContractID("NL-TNM-000122045-X")), ReasonCheckDigit},
		{"iso unknown country", errOf(ParseISOContractID("ZZ-TNM-000122045")), ReasonCountryCode},
		{"din format", errOf(ParseDINContractID("NL-TNM-00012")), ReasonFormat},
		{"too short", errOf(ParseISOContractID("NL")), ReasonFormat},
		{"emi3 instance shape is a format failure", errOf(ParseEMI3ContractID("NL-TNM-000122045-U")), ReasonFormat},
		{"unsupported standard", errOf(NewContractID("NL-TNM-000122045-U", unsupportedStandard{})), ReasonFormat},
	})
}

func TestReasonContractIDConversion(t *testing.T) {
	emi3 := must(NewContractID("NL-TNM-C10122045", ContractIDStandardEMI3))
	iso := must(NewContractID("NL-TNM-000122045-U", ContractIDStandardISO))
	isoNotDIN := must(NewContractID("NL-TNM-123122045-R", ContractIDStandardISO))
	unknown := &ContractID{standard: unsupportedStandard{}}

	assertReasons(t, []reasonCase{
		{"emi3 without C0 to din", errOf(emi3.ToDIN()), ReasonUnconvertible},
		{"iso without 00 to din", errOf(isoNotDIN.ToDIN()), ReasonUnconvertible},
		{"iso with a non EMI3 instance to emi3", errOf(iso.ToEMI3()), ReasonUnconvertible},
		{"unsupported standard to din", errOf(unknown.ToDIN()), ReasonUnconvertible},
		{"unsupported standard to emi3", errOf(unknown.ToEMI3()), ReasonUnconvertible},
		{"unsupported standard to iso", errOf(unknown.ToISO()), ReasonUnconvertible},
	})

	// Go converts an ISO id whose instance is EMI3-shaped; the existing message is kept.
	converted, err := must(NewContractID("NL-TNM-C00122045-K", ContractIDStandardISO)).ToEMI3()
	if err != nil {
		t.Fatalf("ISO -> EMI3: %v", err)
	}
	if got := converted.String(); got != "NL-TNM-C00122045-K" {
		t.Errorf("ISO -> EMI3 = %q", got)
	}
	_, err = iso.ToEMI3()
	if !errors.Is(err, ErrInvalidContractID) || !strings.Contains(err.Error(), "does not match the EMI3 format") {
		t.Errorf("ISO -> EMI3 error changed: %v", err)
	}
}

func TestReasonEvseIDISO(t *testing.T) {
	sevens := strings.Repeat("7", 32)
	assertReasons(t, []reasonCase{
		{"FR*DEMO*E1", errOf(ParseEvseIDISO("FR*DEMO*E1")), ReasonOperatorID},
		{"NL*TNM*840*6487", errOf(ParseEvseIDISO("NL*TNM*840*6487")), ReasonIDType},
		{"ZZ*TNM*E840", errOf(ParseEvseIDISO("ZZ*TNM*E840")), ReasonCountryCode},
		{"F1*TNM*E840", errOf(ParseEvseIDISO("F1*TNM*E840")), ReasonCountryCode},
		{"ZZ*TNM*840", errOf(ParseEvseIDISO("ZZ*TNM*840")), ReasonCountryCode},
		{"NL*TNM*E", errOf(ParseEvseIDISO("NL*TNM*E")), ReasonPowerOutletID},
		{"NL*TNM*E + 32 sevens", errOf(ParseEvseIDISO("NL*TNM*E" + sevens)), ReasonPowerOutletID},
		{"NL*TNM*E84é", errOf(ParseEvseIDISO("NL*TNM*E84é")), ReasonPowerOutletID},
		{"lowercase nl*tnm*e84é", errOf(ParseEvseIDISO("nl*tnm*e84é")), ReasonPowerOutletID},
		{"NLDEMOE1", errOf(ParseEvseIDISO("NLDEMOE1")), ReasonFormat},
		{"NL*TNM", errOf(ParseEvseIDISO("NL*TNM")), ReasonFormat},
		{"NLTNM*E84é", errOf(ParseEvseIDISO("NLTNM*E84é")), ReasonFormat},
		{"DEAB7E840*6487*1é", errOf(ParseEvseIDISO("DEAB7E840*6487*1é")), ReasonFormat},
		{"NL*TNME + 32 sevens *1", errOf(ParseEvseIDISO("NL*TNME" + sevens + "*1")), ReasonFormat},
		{"empty", errOf(ParseEvseIDISO("")), ReasonFormat},
	})
}

func TestReasonEvseIDDIN(t *testing.T) {
	assertReasons(t, []reasonCase{
		{"+4A*810*000", errOf(ParseEvseIDDIN("+4A*810*000")), ReasonPhoneCountryCode},
		{"+49*AB7*840", errOf(ParseEvseIDDIN("+49*AB7*840")), ReasonOperatorID},
		{"+49*810*00A", errOf(ParseEvseIDDIN("+49*810*00A")), ReasonPowerOutletID},
		{"+49810000", errOf(ParseEvseIDDIN("+49810000")), ReasonFormat},
		{"+49810*000*00A", errOf(ParseEvseIDDIN("+49810*000*00A")), ReasonFormat},
		{"+49*8100001*438", errOf(ParseEvseIDDIN("+49*8100001*438")), ReasonFormat},
	})
}

func TestReasonEvseID(t *testing.T) {
	assertReasons(t, []reasonCase{
		{"DEAB7E840*6487*1é", errOf(ParseEvseID("DEAB7E840*6487*1é")), ReasonFormat},
		{"+49810*000*00A", errOf(ParseEvseID("+49810*000*00A")), ReasonFormat},
		{"*NL*TNM*E840", errOf(ParseEvseID("*NL*TNM*E840")), ReasonFormat},
		{"FR*DEMO*E1", errOf(ParseEvseID("FR*DEMO*E1")), ReasonOperatorID},
		{"NL*TNM*840*6487", errOf(ParseEvseID("NL*TNM*840*6487")), ReasonIDType},
		// The ISO cause wrapped inside is country-code: only the outer *ParseError says operator-id.
		{"+49*AB7*840", errOf(ParseEvseID("+49*AB7*840")), ReasonOperatorID},
		{"49*810*00A", errOf(ParseEvseID("49*810*00A")), ReasonPowerOutletID},
	})

	_, err := ParseEvseID("NL*TNM*840*6487")
	want := "invalid EVSE id: 'NL*TNM*840*6487': ISO: does not match the ISO 15118 format; DIN: does not match the DIN format"
	if err == nil || err.Error() != want {
		t.Errorf("NewEvseID message = %v, want %q", err, want)
	}
}

func TestReasonEvseIDFromParts(t *testing.T) {
	assertReasons(t, []reasonCase{
		{"(ZZ,TNM,840)", errOf(ParseEvseIDFromParts("ZZ", "TNM", "840")), ReasonCountryCode},
		{"(NL,DEMO,840)", errOf(ParseEvseIDFromParts("NL", "DEMO", "840")), ReasonOperatorID},
		{"(NL,TNM,84é)", errOf(ParseEvseIDFromParts("NL", "TNM", "84é")), ReasonPowerOutletID},
		{"(+49,AB7,840) DIN got further", errOf(ParseEvseIDFromParts("+49", "AB7", "840")), ReasonOperatorID},
		{"iso (ZZ,TNM,840)", errOf(ParseEvseIDISOFromParts("ZZ", "TNM", "840")), ReasonCountryCode},
		{"iso (NL,DEMO,840)", errOf(ParseEvseIDISOFromParts("NL", "DEMO", "840")), ReasonOperatorID},
		{"iso (NL,TNM,84é)", errOf(ParseEvseIDISOFromParts("NL", "TNM", "84é")), ReasonPowerOutletID},
		{"din (4A,810,000)", errOf(ParseEvseIDDINFromParts("4A", "810", "000")), ReasonPhoneCountryCode},
		{"din (49,AB7,840)", errOf(ParseEvseIDDINFromParts("49", "AB7", "840")), ReasonOperatorID},
		{"din (49,810,00A)", errOf(ParseEvseIDDINFromParts("49", "810", "00A")), ReasonPowerOutletID},
	})
}
