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

// ok marks a row that parses under a policy.
const ok Reason = ""

// separatorRow is one row of the shared cross-port matrix (#127): the outcome under
// LENIENT, CONSISTENT and COMPACT.
type separatorRow struct {
	input                        string
	lenient, consistent, compact Reason
}

func (r separatorRow) expected(policy SeparatorPolicy) Reason {
	switch policy {
	case SeparatorPolicyConsistent:
		return r.consistent
	case SeparatorPolicyCompact:
		return r.compact
	default:
		return r.lenient
	}
}

// The ISO and EMI3 rows apply to both standards.
var isoAndEMI3SeparatorRows = []separatorRow{
	{"NL-TNM-C00122045-K", ok, ok, ReasonFormat},
	{"NLTNMC00122045K", ok, ok, ok},
	{"NLTNMC00122045", ok, ok, ok},
	{"NL-TNM-C00122045", ok, ok, ReasonFormat},
	{"nl-tnm-c00122045-k", ok, ok, ReasonFormat},
	{"NL-TNM-C00122045K", ok, ReasonFormat, ReasonFormat},
	{"NL-TNMC00122045-K", ok, ReasonFormat, ReasonFormat},
	{"NLTNMC00122045-K", ok, ReasonFormat, ReasonFormat},
	{"NL-TNMC00122045K", ok, ReasonFormat, ReasonFormat},
	{"NLTNM-C00122045", ok, ReasonFormat, ReasonFormat},
	{"NL-TNMC00122045X", ReasonCheckDigit, ReasonFormat, ReasonFormat},
	{"NL-TNM-C00122045-X", ReasonCheckDigit, ReasonCheckDigit, ReasonFormat},
	{"NL-TNM-C00122045-", ReasonFormat, ReasonFormat, ReasonFormat},
	{"NL*TNM*C00122045*K", ReasonFormat, ReasonFormat, ReasonFormat},
}

var dinSeparatorRows = []separatorRow{
	{"NL*TNM*122045*0", ok, ok, ReasonFormat},
	{"NL-TNM-122045-0", ok, ok, ReasonFormat},
	{"NLTNM1220450", ok, ok, ok},
	{"NL*TNM*122045", ok, ok, ReasonFormat},
	{"NL*TNM-122045*0", ok, ReasonFormat, ReasonFormat},
	{"NL*TNM122045*0", ok, ReasonFormat, ReasonFormat},
}

func TestNewContractIDWithSeparatorPolicy(t *testing.T) {
	groups := []struct {
		standard ContractIDStandard
		rows     []separatorRow
		rendered string
	}{
		{ContractIDStandardISO, isoAndEMI3SeparatorRows, "NL-TNM-C00122045-K"},
		{ContractIDStandardEMI3, isoAndEMI3SeparatorRows, "NL-TNM-C00122045-K"},
		{ContractIDStandardDIN, dinSeparatorRows, "NL-TNM-122045-0"},
	}
	policies := []SeparatorPolicy{SeparatorPolicyLenient, SeparatorPolicyConsistent, SeparatorPolicyCompact}

	for _, g := range groups {
		for _, row := range g.rows {
			for _, policy := range policies {
				t.Run(g.standard.String()+" "+row.input+" under "+policy.String(), func(t *testing.T) {
					want := row.expected(policy)
					cid, err := NewContractIDWithSeparatorPolicy(row.input, g.standard, policy)
					if want == ok {
						if err != nil {
							t.Fatalf("unexpected error: %v", err)
						}
						if got := cid.String(); got != g.rendered {
							t.Errorf("String() = %q, want %q", got, g.rendered)
						}
						return
					}
					if err == nil {
						t.Fatalf("expected a %q failure, got %v", want, cid)
					}
					if got := reasonOf(err); got != want {
						t.Errorf("reason = %q, want %q (%v)", got, want, err)
					}
					if !errors.Is(err, ErrInvalidContractID) {
						t.Errorf("errors.Is(%v, ErrInvalidContractID) = false", err)
					}
					parser, _ := parserForStandard(g.standard)
					policyMessage := "does not follow the " + policy.String() + " separator policy for " + parser.Name()
					if row.lenient != want {
						// Only a rejection by the policy itself carries the policy message.
						wantMessage := "invalid contract id: '" + row.input + "': " + policyMessage
						if err.Error() != wantMessage {
							t.Errorf("message = %q, want %q", err.Error(), wantMessage)
						}
					} else if strings.Contains(err.Error(), "separator policy") {
						t.Errorf("message %q names the separator policy", err.Error())
					}
				})
			}
		}
	}
}

func TestNewContractIDAppliesTheConsistentPolicy(t *testing.T) {
	rejected := []struct {
		input    string
		standard ContractIDStandard
	}{
		{"NL-TNMC00122045K", ContractIDStandardISO},
		{"NLTNMC00122045-K", ContractIDStandardEMI3},
		{"NL*TNM-122045*0", ContractIDStandardDIN},
	}
	for _, tt := range rejected {
		t.Run("rejects "+tt.input, func(t *testing.T) {
			cid, err := NewContractID(tt.input, tt.standard)
			if err == nil {
				t.Fatalf("expected a failure, got %v", cid)
			}
			if got := reasonOf(err); got != ReasonFormat {
				t.Errorf("reason = %q, want %q", got, ReasonFormat)
			}
			parser, _ := parserForStandard(tt.standard)
			want := "invalid contract id: '" + tt.input + "': does not follow the CONSISTENT separator policy for " + parser.Name()
			if err.Error() != want {
				t.Errorf("message = %q, want %q", err.Error(), want)
			}
		})
	}

	accepted := []struct {
		input    string
		standard ContractIDStandard
		want     string
	}{
		{"NL-TNM-C00122045", ContractIDStandardISO, "NL-TNM-C00122045-K"},
		{"NLTNMC00122045K", ContractIDStandardEMI3, "NL-TNM-C00122045-K"},
		{"NL-TNM-C00122045-K", ContractIDStandardISO, "NL-TNM-C00122045-K"},
		{"NL*TNM*122045*0", ContractIDStandardDIN, "NL-TNM-122045-0"},
	}
	for _, tt := range accepted {
		t.Run("accepts "+tt.input, func(t *testing.T) {
			cid, err := NewContractID(tt.input, tt.standard)
			if err != nil {
				t.Fatalf("unexpected error: %v", err)
			}
			if got := cid.String(); got != tt.want {
				t.Errorf("String() = %q, want %q", got, tt.want)
			}
		})
	}
}

func TestExplicitLenientPolicyKeepsTheOldBehaviour(t *testing.T) {
	tests := []struct {
		input    string
		standard ContractIDStandard
		want     string
	}{
		{"NL-TNMC00122045K", ContractIDStandardISO, "NL-TNM-C00122045-K"},
		{"NLTNMC00122045-K", ContractIDStandardEMI3, "NL-TNM-C00122045-K"},
		{"NL*TNM-122045*0", ContractIDStandardDIN, "NL-TNM-122045-0"},
	}
	for _, tt := range tests {
		t.Run(tt.input, func(t *testing.T) {
			cid, err := NewContractIDWithSeparatorPolicy(tt.input, tt.standard, SeparatorPolicyLenient)
			if err != nil {
				t.Fatalf("unexpected error: %v", err)
			}
			if got := cid.String(); got != tt.want {
				t.Errorf("String() = %q, want %q", got, tt.want)
			}
		})
	}
}

func TestSeparatorPolicyString(t *testing.T) {
	tests := map[SeparatorPolicy]string{
		SeparatorPolicyLenient:    "LENIENT",
		SeparatorPolicyConsistent: "CONSISTENT",
		SeparatorPolicyCompact:    "COMPACT",
		SeparatorPolicy(42):       "SeparatorPolicy(42)",
	}
	for policy, want := range tests {
		if got := policy.String(); got != want {
			t.Errorf("SeparatorPolicy(%d).String() = %q, want %q", int(policy), got, want)
		}
	}
	var zero SeparatorPolicy
	if zero != SeparatorPolicyConsistent {
		t.Errorf("zero value = %v, want CONSISTENT", zero)
	}
}

func TestNewContractIDWithUnknownSeparatorPolicy(t *testing.T) {
	for _, policy := range []SeparatorPolicy{SeparatorPolicy(-1), SeparatorPolicy(42)} {
		t.Run(policy.String(), func(t *testing.T) {
			_, err := NewContractIDWithSeparatorPolicy("NLTNMC00122045K", ContractIDStandardISO, policy)
			if err == nil {
				t.Fatal("expected an error")
			}
			if got := reasonOf(err); got != ReasonFormat {
				t.Errorf("reason = %q, want %q", got, ReasonFormat)
			}
			if !errors.Is(err, ErrInvalidContractID) {
				t.Errorf("errors.Is(%v, ErrInvalidContractID) = false", err)
			}
			if !strings.Contains(err.Error(), "unknown separator policy "+policy.String()) {
				t.Errorf("message %q does not name the unknown policy", err.Error())
			}
		})
	}
}
