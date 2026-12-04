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
)

// CountryCode represents a two-letter country code as defined by ISO 3166-1 alpha-2.
type CountryCode struct {
	value string
}

// NewCountryCode creates a new CountryCode if the provided value is valid.
// It returns an error if the value is not a valid ISO 3166-1 alpha-2 code.
func NewCountryCode(code string) (*CountryCode, error) {
	normalized := asciiUpper(code)
	if !isValidCountryCode(normalized) {
		return nil, withReason(ReasonCountryCode, fmt.Errorf("%w: '%s'", ErrInvalidCountryCode, code))
	}
	return &CountryCode{value: normalized}, nil
}

// String returns the canonical string representation of the CountryCode.
func (cc *CountryCode) String() string {
	return cc.value
}

// Value returns the underlying string value of the CountryCode.
func (cc *CountryCode) Value() string {
	return cc.value
}

// isValidCountryCode expects an upper-cased value and checks it against the ISO 3166-1
// alpha-2 list shared with the Scala reference (see iso3166_alpha2.go).
func isValidCountryCode(code string) bool {
	_, ok := iso3166Alpha2[code]
	return ok
}
