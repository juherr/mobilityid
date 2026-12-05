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

import "fmt"

// SeparatorPolicy says how strictly NewContractIDWithSeparatorPolicy treats the optional
// separators between country code, provider id, instance and check digit. A rejected input
// fails with ReasonFormat.
type SeparatorPolicy int

const (
	// SeparatorPolicyConsistent accepts no separator at all, or the same separator at every
	// position. It is the zero value and the behaviour of NewContractID.
	SeparatorPolicyConsistent SeparatorPolicy = iota
	// SeparatorPolicyLenient accepts any combination of separators the standard's format
	// allows.
	SeparatorPolicyLenient
	// SeparatorPolicyCompact accepts no separator at all.
	SeparatorPolicyCompact
)

// String returns LENIENT, CONSISTENT or COMPACT, and SeparatorPolicy(n) for an unknown value.
func (p SeparatorPolicy) String() string {
	switch p {
	case SeparatorPolicyLenient:
		return "LENIENT"
	case SeparatorPolicyConsistent:
		return "CONSISTENT"
	case SeparatorPolicyCompact:
		return "COMPACT"
	default:
		return fmt.Sprintf("SeparatorPolicy(%d)", int(p))
	}
}

func (p SeparatorPolicy) known() bool {
	return p >= SeparatorPolicyConsistent && p <= SeparatorPolicyCompact
}

// follows reports whether the separators of s, an input the full regex of its standard
// already matched, follow p; positions is 3 when a check digit was given, 2 otherwise.
func (p SeparatorPolicy) follows(s string, positions int) bool {
	switch p {
	case SeparatorPolicyConsistent:
		separators := separatorsOf(s)
		if len(separators) == 0 {
			return true
		}
		if len(separators) != positions {
			return false
		}
		for _, c := range separators {
			if c != separators[0] {
				return false
			}
		}
		return true
	case SeparatorPolicyCompact:
		return len(separatorsOf(s)) == 0
	default:
		return true
	}
}

// separatorsOf returns the bytes of s that are neither ASCII letters nor digits.
func separatorsOf(s string) []byte {
	var separators []byte
	for i := 0; i < len(s); i++ {
		if c := s[i]; !isASCIILetter(c) && (c < '0' || c > '9') {
			separators = append(separators, c)
		}
	}
	return separators
}
