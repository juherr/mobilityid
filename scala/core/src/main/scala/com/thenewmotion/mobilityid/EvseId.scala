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

import scala.util.Try
import scala.util.matching.Regex

sealed trait EvseId {
  def countryCode: CountryId
  def operatorId: OperatorId
  def powerOutletId: String

  protected val separator = "*"

  protected def normalizedId =
    List(countryCode.toString, operatorId.toString, powerOutletId).mkString(separator)

  override def toString = normalizedId
}

private case class Error(priority: Int, desc: String, reason: ParseFailureReason)

trait EvseIdFormat[T <: EvseId] {
  def Description: String
  def CountryCodeRegex: Regex
  def OperatorCode: Regex
  def PowerOutletId: Regex
  def EvseIdRegex: Regex

  def apply(countryCode: String, operatorId: String, powerOutletId: String): T =
    validateAndCreate(Ascii.toUpperCase(countryCode), Ascii.toUpperCase(operatorId), Ascii.toUpperCase(powerOutletId))

  private[mobilityid] def create(countryCode: String, operatorId: String, powerOutletId: String): T

  def apply(evseId: String): Option[T] = tryParse(evseId).toOption

  private[mobilityid] def tryParse(evseId: String): Either[ParseFailure, T] = {
    val IdRegex = EvseIdRegex
    evseId match {
      case IdRegex(c, o, po) =>
        try Right(apply(c, o, po))
        catch { case e: ValidationException => Left(e.toParseFailure) }
      case _ => Left(ParseFailure(s"Invalid $Description EVSE ID: $evseId", diagnose(evseId)))
    }
  }

  /** Names the failing segment of an id the full pattern rejected. */
  private[mobilityid] def diagnose(evseId: String): ParseFailureReason

  private[mobilityid] def countryCodeReason: ParseFailureReason

  private[mobilityid] def validate(countryCode: String, operatorId: String, powerOutletId: String): Either[Error, T] = {

    def parse(part: String, regex: Regex, err: => Error): Either[Error, Unit] =
      regex.unapplySeq(part).toRight(err).map(_ => ())

    for {
      _ <- parse(
        countryCode,
        CountryCodeRegex,
        Error(1, "Invalid countryCode for ISO or DIN format", countryCodeReason)
      )
      _ <- parse(
        operatorId,
        OperatorCode,
        Error(2, s"Invalid operatorId for $Description format", ParseFailureReason.OperatorId)
      )
      _ <- parse(
        powerOutletId,
        PowerOutletId,
        Error(3, s"Invalid powerOutletId for $Description format", ParseFailureReason.PowerOutletId)
      )
    } yield create(Ascii.toUpperCase(countryCode), Ascii.toUpperCase(operatorId), Ascii.toUpperCase(powerOutletId))
  }

  private[mobilityid] def validateAndCreate(countryCode: String, operatorId: String, powerOutletId: String): T =
    validate(countryCode, operatorId, powerOutletId) match {
      case Right(evseId) => evseId
      case Left(error) => throw new ValidationException(error.desc, error.reason)
    }
}

object EvseId {
  def apply(countryCode: String, operatorId: String, powerOutletId: String): EvseId =
    (
      EvseIdIso.validate(countryCode, operatorId, powerOutletId),
      EvseIdDin.validate(countryCode, operatorId, powerOutletId)
    ) match {
      case (Right(evseId), _) => evseId
      case (_, Right(evseId)) => evseId
      case (Left(error1), Left(error2)) =>
        val error = if (error1.priority >= error2.priority) error1 else error2
        throw new ValidationException(error.desc, error.reason)
    }

  def apply(evseId: String): Option[EvseId] =
    evseId match {
      case EvseIdIso.EvseIdRegex(c, o, po) =>
        Try(EvseIdIso.create(Ascii.toUpperCase(c), Ascii.toUpperCase(o), Ascii.toUpperCase(po))).toOption
      case EvseIdDin.EvseIdRegex(c, o, po) =>
        Try(EvseIdDin.create(Ascii.toUpperCase(c), Ascii.toUpperCase(o), Ascii.toUpperCase(po))).toOption
      case _ => None
    }

  // ISO is tried first, then DIN. The reason is the one of the format the input looks like: a
  // leading letter is ISO, a leading `+` or digit is DIN, anything else is `format`.
  private[mobilityid] def tryParse(evseId: String): Either[ParseFailure, EvseId] =
    EvseIdIso.tryParse(evseId) match {
      case Right(iso) => Right(iso)
      case Left(iso) =>
        EvseIdDin.tryParse(evseId) match {
          case Right(din) => Right(din)
          case Left(din) =>
            val reason = evseId.headOption match {
              case Some(c) if c.isAsciiLetter => iso.reason
              case Some(c) if c == '+' || c.isAsciiDigit => din.reason
              case _ => ParseFailureReason.Format
            }
            Left(ParseFailure(s"Invalid EVSE ID: $evseId (ISO: ${iso.message}; DIN: ${din.message})", reason))
        }
    }

  /** Splits on every `*`, keeping trailing empty segments: `(country, operator, rest)`. */
  private[mobilityid] def segments(evseId: String): Option[(String, String, Seq[String])] =
    evseId.split("\\*", -1).toList match {
      case country :: operator :: rest if rest.nonEmpty => Some((country, operator, rest))
      case _ => None
    }

  object AsEvseId {
    def unapply(evseId: String) = Some(EvseId(evseId))
  }

  def unapply(x: EvseId): Option[String] = Some(x.toString)
}

object EvseIdDin extends EvseIdFormat[EvseIdDin] {
  val Description = "DIN"
  val CountryCodeRegex = PhoneCountryCode.Regex
  val OperatorCode = OperatorIdDin.Regex
  val PowerOutletId = """([0-9\*]{1,32})""".r
  val EvseIdRegex = s"""$CountryCodeRegex\\*$OperatorCode\\*$PowerOutletId""".r

  def apply(cc: PhoneCountryCode, o: OperatorIdDin, powerOutletId: String): EvseIdDin =
    EvseIdDinImpl(cc, o, powerOutletId)

  override private[mobilityid] def create(cc: String, operatorId: String, powerOutletId: String): EvseIdDin = {
    val ccWithPlus = if (cc.startsWith("+")) cc else s"+$cc"
    apply(PhoneCountryCode(ccWithPlus), OperatorIdDin(operatorId), powerOutletId)
  }

  override private[mobilityid] def countryCodeReason: ParseFailureReason = ParseFailureReason.PhoneCountryCode

  private val CountryAndOperatorPrefix = """\+?[0-9]{4,}""".r
  private val OverlongOperator = """[0-9]{7,}""".r

  // Separators are mandatory in DIN, so a digit run too long for its segment may be a missing
  // separator (`+49810*000*1`): `format`.
  override private[mobilityid] def diagnose(evseId: String): ParseFailureReason =
    EvseId.segments(evseId) match {
      case Some((country, operator, rest))
          if !CountryAndOperatorPrefix.matches(country) && !OverlongOperator.matches(operator) =>
        validate(country, operator, rest.mkString("*")).left.toOption.fold[ParseFailureReason](
          ParseFailureReason.Format
        )(_.reason)
      case _ => ParseFailureReason.Format
    }
}

sealed trait EvseIdDin extends EvseId

private case class EvseIdDinImpl(
    countryCode: PhoneCountryCode,
    operatorId: OperatorIdDin,
    powerOutletId: String
) extends EvseIdDin

object EvseIdIso extends EvseIdFormat[EvseIdIso] {
  val Description = "ISO"
  val CountryCodeRegex = CountryCode.Regex
  val OperatorCode = PartyCode.Regex
  val IdType = "E"
  val PowerOutletId = """([A-Za-z0-9\*]{1,31})""".r
  // The id type is matched case-insensitively like the rest of the id (OCPI CiString, OCHP ABNF);
  // rendering keeps the uppercase IdType.
  val EvseIdRegex = s"""$CountryCodeRegex\\*?$OperatorCode\\*?[Ee]$PowerOutletId""".r

  def apply(cc: CountryCode, o: OperatorIdIso, powerOutletId: String): EvseIdIso =
    EvseIdIsoImpl(cc, o, powerOutletId)

  override private[mobilityid] def create(cc: String, operatorId: String, powerOutletId: String): EvseIdIso =
    apply(CountryCode(cc), OperatorIdIso(operatorId), powerOutletId)

  override private[mobilityid] def countryCodeReason: ParseFailureReason = ParseFailureReason.CountryCode

  private val CountryAndOperatorPrefix = """[A-Za-z]{2}[A-Za-z0-9]{3}""".r
  private val OperatorAndIdTypePrefix = """[A-Za-z0-9]{3}[Ee]""".r

  // Only the starred form `country*operator*Eoutlet` splits reliably; compact or mixed forms are
  // `format`.
  override private[mobilityid] def diagnose(evseId: String): ParseFailureReason =
    EvseId.segments(evseId) match {
      case None => ParseFailureReason.Format
      case Some((country, _, _)) if CountryAndOperatorPrefix.findPrefixOf(country).isDefined =>
        ParseFailureReason.Format
      case Some((_, operator, _))
          if operator.length > 3 && OperatorAndIdTypePrefix.findPrefixOf(operator).isDefined =>
        ParseFailureReason.Format
      case Some((country, _, _)) if !CountryCode.isValid(country) => ParseFailureReason.CountryCode
      case Some((_, operator, _)) if !PartyCode.isValid(operator) => ParseFailureReason.OperatorId
      case Some((_, _, rest)) =>
        val typedOutlet = rest.mkString("*")
        if (!typedOutlet.startsWith("E") && !typedOutlet.startsWith("e")) ParseFailureReason.IdType
        else if (PowerOutletId.unapplySeq(typedOutlet.substring(1)).isEmpty) ParseFailureReason.PowerOutletId
        else ParseFailureReason.Format
    }
}

sealed trait EvseIdIso extends EvseId {
  def toCompactString: String = toString.replace(separator, "")

  def partyId: PartyId
}

private case class EvseIdIsoImpl(
    countryCode: CountryCode,
    operatorId: OperatorIdIso,
    powerOutletId: String
) extends EvseIdIso {
  override def normalizedId =
    Seq(countryCode.toString, operatorId.toString, EvseIdIso.IdType + powerOutletId).mkString(separator)

  def partyId = PartyId(countryCode, operatorId)
}
