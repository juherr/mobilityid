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

package com.thenewmotion.mobilityid

import java.util.Locale

sealed trait ProviderId {
  def id: String
}

private case class ProviderIdImpl(partyCode: PartyCode) extends ProviderId {
  override def toString = partyCode.toString
  def id = partyCode.id
}

object ProviderId {
  def isValid(id: String): Boolean = PartyCode.isValid(id)

  def apply(id: String): ProviderId = ProviderIdImpl(PartyCode(id, ParseFailureReason.ProviderId))

  def tryParse(id: String): Either[ParseFailure, ProviderId] = ValidationException.attempt(apply(id))
}

sealed trait CountryId {
  def cc: String
}

sealed trait CountryCode extends CountryId

private case class CountryCodeImpl(cc: String) extends CountryCode {
  override def toString = cc
}

object CountryCode {
  val Regex = """([A-Za-z]{2})""".r

  lazy val isoCountries: Set[String] = Locale.getISOCountries.toSet

  def isValid(countryCode: String): Boolean = countryCode match {
    case Regex(_) if isoCountries.contains(Ascii.toUpperCase(countryCode)) => true
    case _ => false
  }

  def apply(countryCode: String): CountryCode =
    if (isValid(countryCode)) {
      CountryCodeImpl(Ascii.toUpperCase(countryCode))
    } else throw new ValidationException(
      "Country Code must be valid according to ISO 3166-1 alpha-2",
      ParseFailureReason.CountryCode
    )

  def tryParse(countryCode: String): Either[ParseFailure, CountryCode] =
    ValidationException.attempt(apply(countryCode))
}

sealed trait PhoneCountryCode extends CountryId

private case class PhoneCountryCodeImpl(cc: String) extends PhoneCountryCode {
  override def toString = cc
}

object PhoneCountryCode {
  val Regex = """\+?([0-9]{1,3})""".r

  def isValid(id: String): Boolean = id match {
    case Regex(_) => true
    case _ => false
  }

  def apply(countryCode: String): PhoneCountryCode =
    if (isValid(countryCode)) {
      PhoneCountryCodeImpl(Ascii.toUpperCase(countryCode))
    } else throw new ValidationException(
      s"phone Country Code must start with a '+' sign and be followed by 1-3 digits. (Was: $countryCode)",
      ParseFailureReason.PhoneCountryCode
    )

  def tryParse(countryCode: String): Either[ParseFailure, PhoneCountryCode] =
    ValidationException.attempt(apply(countryCode))
}

/**
 * A party ID is the part of an EMA-ID or ISO-style EVSE-ID that identifies the provider or operator. It is the
 * combination of a country code and a party code. Examples are "NL-TNM" or "DE*AW8".
 */
sealed trait PartyId {
  def countryCode: CountryCode
  def partyCode: String

  def toCompactString: String
}

private case class PartyIdImpl(countryCode: CountryCode, party: PartyCode) extends PartyId {

  override def toString = s"$countryCode-$partyCode"

  def toCompactString = s"$countryCode$partyCode"

  def partyCode = party.toString
}

object PartyId {
  private val Regex = s"([A-Za-z]{2})[-*]?${PartyCode.Regex}".r

  def apply(partyId: String): Option[PartyId] = partyId match {
    case Regex(cc, partyCode) =>
      try
        Some(PartyIdImpl(CountryCode(cc), PartyCode(partyCode, ParseFailureReason.ProviderId)))
      catch {
        case e: IllegalArgumentException => None
      }
    case _ => None
  }

  /** Fails with `format` when the shape is wrong, else with the reason of the country or party code. */
  def tryParse(partyId: String): Either[ParseFailure, PartyId] = partyId match {
    case Regex(cc, partyCode) =>
      ValidationException.attempt(PartyIdImpl(CountryCode(cc), PartyCode(partyCode, ParseFailureReason.ProviderId)))
    case _ => Left(ParseFailure(s"Invalid party ID: $partyId", ParseFailureReason.Format))
  }

  def apply(countryCode: CountryCode, providerId: ProviderId): PartyId = providerId match {
    case ProviderIdImpl(partyCode) => PartyIdImpl(countryCode, partyCode)
  }

  def apply(countryCode: CountryCode, operatorId: OperatorIdIso): PartyId = operatorId match {
    case OperatorIdIsoImpl(partyCode) => PartyIdImpl(countryCode, partyCode)
  }
}

/**
 * A party code is the three-letter identifier for parties in the EV market, like "TNM" for NewMotion
 */
sealed private trait PartyCode {
  def id: String
}

private case class PartyCodeImpl(id: String) extends PartyCode {
  override def toString = id
}

private object PartyCode {

  val Regex = """([A-Za-z0-9]{3})""".r

  def isValid(id: String): Boolean = id match {
    case Regex(_) => true
    case _ => false
  }

  def apply(id: String, reason: ParseFailureReason): PartyCode =
    if (isValid(id)) {
      PartyCodeImpl(Ascii.toUpperCase(id))
    } else throw new ValidationException(
      "OperatorId must have a length of 3 and be ASCII letters or digits",
      reason
    )
}
