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
	"fmt"
	"regexp"
	"strings"
)

var (
	evseIDDINRegex                     = regexp.MustCompile(`^(\+?[0-9]{1,3})\*([0-9]{3,6})\*([0-9*]{1,32})$`)
	evseIDDINFromPartsPowerOutletRegex = regexp.MustCompile(`^[0-9*]{1,32}$`)
	// A phone country code that runs into the operator id, or an operator id too long to be
	// one, means a separator is missing: the segments cannot be told apart.
	evseIDDINCountryAndOperatorRegex = regexp.MustCompile(`^\+?[0-9]{4,}$`)
	evseIDDINOverlongOperatorRegex   = regexp.MustCompile(`^[0-9]{7,}$`)
)

// EvseIDDIN represents an EVSE identifier in DIN format.
type EvseIDDIN struct {
	countryCode   *PhoneCountryCode
	operatorID    *OperatorIDDIN
	powerOutletID string
}

// NewEvseIDDIN parses a DIN EVSE ID. Every failure wraps ErrInvalidEvseID and the error of the
// failing part.
func NewEvseIDDIN(id string) (*EvseIDDIN, error) {
	eid, err := parseEvseIDDIN(id)
	if err != nil {
		return nil, rewrap(err, fmt.Errorf("%w: '%s': %w", ErrInvalidEvseID, id, err))
	}
	return eid, nil
}

// parseEvseIDDIN does the work of NewEvseIDDIN and returns the bare error of the failing part.
func parseEvseIDDIN(id string) (*EvseIDDIN, error) {
	matches := evseIDDINRegex.FindStringSubmatch(asciiUpper(id))
	if len(matches) != 4 {
		return nil, withReason(diagnoseEvseIDDIN(id), errors.New("does not match the DIN format"))
	}

	ccRaw := matches[1]
	if !strings.HasPrefix(ccRaw, "+") {
		ccRaw = "+" + ccRaw
	}
	cc, err := NewPhoneCountryCode(ccRaw)
	if err != nil {
		return nil, err
	}
	op, err := NewOperatorIDDIN(matches[2])
	if err != nil {
		return nil, err
	}

	return &EvseIDDIN{
		countryCode:   cc,
		operatorID:    op,
		powerOutletID: matches[3],
	}, nil
}

// diagnoseEvseIDDIN names the failing segment of a DIN EVSE id the full pattern rejected. Its
// separators are mandatory, and a digit run too long for its segment may be a missing
// separator (+49810*000*1), so it is ReasonFormat.
func diagnoseEvseIDDIN(id string) Reason {
	parts := strings.Split(id, "*")
	if len(parts) < 3 {
		return ReasonFormat
	}
	country, operator := parts[0], parts[1]
	if evseIDDINCountryAndOperatorRegex.MatchString(country) || evseIDDINOverlongOperatorRegex.MatchString(operator) {
		return ReasonFormat
	}
	if _, reason := evseIDPartsFailure(country, operator, strings.Join(parts[2:], "*"), false); reason != "" {
		return reason
	}
	return ReasonFormat
}

// NewEvseIDDINFromParts builds a DIN EVSE ID from its components.
func NewEvseIDDINFromParts(countryCode string, operatorID string, powerOutletID string) (*EvseIDDIN, error) {
	ccRaw := asciiUpper(countryCode)
	if !strings.HasPrefix(ccRaw, "+") {
		ccRaw = "+" + ccRaw
	}

	cc, err := NewPhoneCountryCode(ccRaw)
	if err != nil {
		return nil, rewrap(err, fmt.Errorf("%w: %w", ErrInvalidEvseID, err))
	}

	op, err := NewOperatorIDDIN(operatorID)
	if err != nil {
		return nil, rewrap(err, fmt.Errorf("%w: %w", ErrInvalidEvseID, err))
	}

	normalizedPowerOutletID := asciiUpper(powerOutletID)
	if !evseIDDINFromPartsPowerOutletRegex.MatchString(normalizedPowerOutletID) {
		return nil, withReason(ReasonPowerOutletID, fmt.Errorf("%w: invalid power outlet id '%s' for DIN format", ErrInvalidEvseID, powerOutletID))
	}

	return &EvseIDDIN{
		countryCode:   cc,
		operatorID:    op,
		powerOutletID: normalizedPowerOutletID,
	}, nil
}

func (eidd *EvseIDDIN) String() string {
	if eidd.countryCode == nil {
		return ""
	}
	return fmt.Sprintf("%s*%s*%s", eidd.countryCode.Value(), eidd.operatorID.Value(), eidd.powerOutletID)
}

// Value returns the canonical string representation of the DIN EVSE ID.
func (eidd *EvseIDDIN) Value() string {
	return eidd.String()
}
