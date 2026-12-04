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
	evseIDISORegex                     = regexp.MustCompile(`^([A-Z]{2})\*?([A-Z0-9]{3})\*?E([A-Z0-9*]{1,31})$`)
	evseIDISOFromPartsPowerOutletRegex = regexp.MustCompile(`^[A-Z0-9*]{1,31}$`)
	// A country segment that runs into the operator id, or an operator id that runs into the
	// id type, means the separators are missing: the segments cannot be told apart.
	evseIDISOCountryAndOperatorRegex = regexp.MustCompile(`^[A-Z]{2}[A-Z0-9]{3}`)
	evseIDISOOperatorAndIDTypeRegex  = regexp.MustCompile(`^[A-Z0-9]{3}E`)
)

// EvseIDISO represents an EVSE identifier in ISO format.
type EvseIDISO struct {
	countryCode   *CountryCode
	operatorID    *OperatorIDISO
	powerOutletID string
}

// NewEvseIDISO parses an ISO EVSE ID. Every failure wraps ErrInvalidEvseID and the error of
// the failing part.
func NewEvseIDISO(id string) (*EvseIDISO, error) {
	eid, err := parseEvseIDISO(id)
	if err != nil {
		return nil, rewrap(err, fmt.Errorf("%w: '%s': %w", ErrInvalidEvseID, id, err))
	}
	return eid, nil
}

// parseEvseIDISO does the work of NewEvseIDISO and returns the bare error of the failing part.
func parseEvseIDISO(id string) (*EvseIDISO, error) {
	upperID := asciiUpper(id)
	matches := evseIDISORegex.FindStringSubmatch(upperID)
	if len(matches) != 4 {
		return nil, withReason(diagnoseEvseIDISO(upperID), errors.New("does not match the ISO 15118 format"))
	}

	cc, err := NewCountryCode(matches[1])
	if err != nil {
		return nil, err
	}
	op, err := NewOperatorIDISO(matches[2])
	if err != nil {
		return nil, err
	}

	return &EvseIDISO{
		countryCode:   cc,
		operatorID:    op,
		powerOutletID: matches[3],
	}, nil
}

// diagnoseEvseIDISO names the failing segment of an upper-cased ISO EVSE id the full pattern
// rejected. Only the starred form country*operator*Eoutlet splits reliably; compact or mixed
// forms are ReasonFormat.
func diagnoseEvseIDISO(upperID string) Reason {
	parts := strings.Split(upperID, "*")
	if len(parts) < 3 {
		return ReasonFormat
	}
	country, operator, typedOutlet := parts[0], parts[1], strings.Join(parts[2:], "*")
	if evseIDISOCountryAndOperatorRegex.MatchString(country) {
		return ReasonFormat
	}
	if len(operator) > 3 && evseIDISOOperatorAndIDTypeRegex.MatchString(operator) {
		return ReasonFormat
	}
	if !isValidCountryCode(country) {
		return ReasonCountryCode
	}
	if !isValidOperatorIDISO(operator) {
		return ReasonOperatorID
	}
	if !strings.HasPrefix(typedOutlet, "E") {
		return ReasonIDType
	}
	if !evseIDISOFromPartsPowerOutletRegex.MatchString(typedOutlet[1:]) {
		return ReasonPowerOutletID
	}
	return ReasonFormat
}

// NewEvseIDISOFromParts builds an ISO EVSE ID from its components.
func NewEvseIDISOFromParts(countryCode string, operatorID string, powerOutletID string) (*EvseIDISO, error) {
	cc, err := NewCountryCode(countryCode)
	if err != nil {
		return nil, rewrap(err, fmt.Errorf("%w: %w", ErrInvalidEvseID, err))
	}

	op, err := NewOperatorIDISO(operatorID)
	if err != nil {
		return nil, rewrap(err, fmt.Errorf("%w: %w", ErrInvalidEvseID, err))
	}

	// The "E" id type is added by String(); a power outlet id starting with "E" keeps it, as
	// in the Scala reference.
	normalizedPowerOutletID := asciiUpper(powerOutletID)

	if !evseIDISOFromPartsPowerOutletRegex.MatchString(normalizedPowerOutletID) {
		return nil, withReason(ReasonPowerOutletID, fmt.Errorf("%w: invalid power outlet id '%s' for ISO format", ErrInvalidEvseID, powerOutletID))
	}

	return &EvseIDISO{
		countryCode:   cc,
		operatorID:    op,
		powerOutletID: normalizedPowerOutletID,
	}, nil
}

func (eido *EvseIDISO) String() string {
	if eido.countryCode == nil {
		return ""
	}
	return fmt.Sprintf("%s*%s*E%s", eido.countryCode.Value(), eido.operatorID.Value(), eido.powerOutletID)
}

// Value returns the canonical string representation of the ISO EVSE ID.
func (eido *EvseIDISO) Value() string {
	return eido.String()
}

// ToCompactString returns the compact representation without separators.
func (eido *EvseIDISO) ToCompactString() string {
	return strings.ReplaceAll(eido.String(), "*", "")
}

// PartyID derives the PartyID from the ISO country code and operator ID.
func (eido *EvseIDISO) PartyID() (*PartyID, error) {
	return NewPartyID(eido.countryCode.Value() + eido.operatorID.Value())
}
