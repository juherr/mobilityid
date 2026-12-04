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
	"fmt"
	"strconv"
)

var dinToNumericValue map[rune]int

func init() {
	dinToNumericValue = make(map[rune]int)
	// '0' to '9'
	for i := 0; i <= 9; i++ {
		dinToNumericValue[rune('0'+i)] = i
	}
	// 'A' to 'Z'
	for i := 0; i <= 25; i++ {
		dinToNumericValue[rune('A'+i)] = 10 + i
	}
}

// CalculateDIN7064ModXY computes a DIN 7064 Mod X, Y check digit for a given input string.
func CalculateDIN7064ModXY(code string) (string, error) {
	upperCode := asciiUpper(code)

	// Weighted sum of the character values with growing powers of two, as in the reference
	// (DIN SPEC 91286): a digit d at coefficient c adds d*2^c and advances c by one; a letter
	// splits into tens and units, adds tens*2^c + units*2^(c+1) and advances c by two. The
	// reference keeps the raw sum in a machine int, which is exact for the 11-character DIN
	// payload but overflows on long inputs; reducing every step modulo 11 gives the same result
	// on the domain and a valid digit for any length.
	const modulus = 11
	sum, weight := 0, 1 // weight is 2^coefficient mod 11
	step := func(value int) {
		sum = (sum + value*weight) % modulus
		weight = weight * 2 % modulus
	}
	for _, r := range upperCode {
		// Only ASCII uppercase letters and digits, as in the Scala implementation.
		current, ok := dinToNumericValue[r]
		if !ok {
			return "", withReason(ReasonFormat, fmt.Errorf("%w: invalid character '%c' in '%s'; must consist of uppercase ASCII letters and digits", ErrInvalidCheckDigitInput, r, code))
		}
		if current < 10 {
			step(current)
		} else {
			step(current / 10)
			step(current % 10)
		}
	}

	if sum >= 10 {
		return "X", nil
	}
	return strconv.Itoa(sum), nil
}

// VerifyDIN7064ModXY verifies an input string against its DIN 7064 Mod X, Y check digit.
// This function assumes the input string *includes* the check digit at the end.
func VerifyDIN7064ModXY(codeWithCD string) bool {
	if len(codeWithCD) < 1 {
		return false
	}
	normalized := asciiUpper(codeWithCD)
	codeWithoutCD := normalized[:len(normalized)-1]
	expectedCD, err := CalculateDIN7064ModXY(codeWithoutCD)
	if err != nil {
		return false // Cannot calculate check digit, so cannot verify
	}
	return expectedCD == string(normalized[len(normalized)-1])
}
