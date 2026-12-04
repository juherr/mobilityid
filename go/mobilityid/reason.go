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

import "errors"

// Reason is a stable, machine-readable code naming the part of an input that made a parse,
// a construction or a conversion fail. The set is closed and shared with the other ports of
// this library (see ts/README.md); the error message is for humans and may be reworded, the
// reason is not.
type Reason string

// The failure reasons. A component reason is given only when the failing component is
// certain; otherwise the reason is ReasonFormat.
const (
	// ReasonFormat reports the overall shape, or a part that cannot be told apart reliably.
	ReasonFormat Reason = "format"
	// ReasonCountryCode reports an invalid ISO 3166-1 alpha-2 country code.
	ReasonCountryCode Reason = "country-code"
	// ReasonPhoneCountryCode reports an invalid DIN phone country code.
	ReasonPhoneCountryCode Reason = "phone-country-code"
	// ReasonProviderID reports an invalid provider id.
	ReasonProviderID Reason = "provider-id"
	// ReasonOperatorID reports an invalid operator id of an EVSE id (ISO or DIN).
	ReasonOperatorID Reason = "operator-id"
	// ReasonIDType reports an ISO EVSE id without the "E" id type.
	ReasonIDType Reason = "id-type"
	// ReasonPowerOutletID reports an invalid power outlet id of an EVSE id.
	ReasonPowerOutletID Reason = "power-outlet-id"
	// ReasonInstance reports an invalid instance value of a contract id.
	ReasonInstance Reason = "instance"
	// ReasonCheckDigit reports a contract id check digit that differs from the computed one.
	ReasonCheckDigit Reason = "check-digit"
	// ReasonUnconvertible reports a contract id that cannot reach the requested standard.
	ReasonUnconvertible Reason = "unconvertible"
)

// ParseError is the outermost error returned by every constructor, parser, FromParts
// factory, conversion and UnmarshalText of this package. Its message is the one of the error
// it wraps, so errors.Is still matches the sentinels of errors.go; read the reason with
// errors.As:
//
//	var pe *mobilityid.ParseError
//	if errors.As(err, &pe) {
//		log.Println(pe.Reason)
//	}
type ParseError struct {
	// Reason names the failing part of the input.
	Reason Reason
	err    error
}

// Error returns the message of the wrapped error.
func (e *ParseError) Error() string {
	if e.err == nil {
		return string(e.Reason)
	}
	return e.err.Error()
}

// Unwrap returns the wrapped error, so errors.Is and errors.As see its sentinels.
func (e *ParseError) Unwrap() error {
	return e.err
}

// withReason wraps err in a *ParseError carrying reason.
func withReason(reason Reason, err error) error {
	return &ParseError{Reason: reason, err: err}
}

// rewrap wraps err (a message built around cause) in a *ParseError carrying the reason of
// cause, ReasonFormat when cause has none.
func rewrap(cause error, err error) error {
	return withReason(reasonOf(cause), err)
}

// reasonOf returns the reason of the first *ParseError in the chain of err, ReasonFormat
// when there is none.
func reasonOf(err error) Reason {
	var pe *ParseError
	if errors.As(err, &pe) {
		return pe.Reason
	}
	return ReasonFormat
}
