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

import scala.annotation.{implicitNotFound, nowarn}
import scala.util.Try
import scala.util.matching.Regex

import ContractIdParser.{DINParser, EMI3Parser}
import ContractIdStandard._

sealed trait ContractIdStandard

object ContractIdStandard {
  trait EMI3 extends ContractIdStandard
  trait ISO extends ContractIdStandard
  trait DIN extends ContractIdStandard
}

sealed trait ContractIdParser[T <: ContractIdStandard] {
  def InstanceRegex: Regex
  def FullRegex: Regex
  def name: String
  def computeCheckDigit(s: String): Char

  def validateInstanceValue(s: String): Unit = {
    val r = InstanceRegex
    s match {
      case r(_) =>
      case _ =>
        throw new ValidationException(s"$s is not a valid instance value for $name format", ParseFailureReason.Instance)
    }
  }
}

object ContractIdParser {

  private val CheckDigitRegex = "([A-Za-z0-9])".r

  implicit object ISOParser extends ContractIdParser[ISO] {
    override val InstanceRegex: Regex = "([A-Za-z0-9]{9})".r

    override val FullRegex: Regex =
      ("^" +
        CountryCode.Regex +
        "(?:-?)" +
        PartyCode.Regex +
        "(?:-?)" +
        InstanceRegex +
        "(?:(?:-?)" +
        CheckDigitRegex +
        ")?$").r

    override val name = "ISO 15118-1"

    override def computeCheckDigit(s: String): Char = CheckDigitIso(s)
  }

  implicit object EMI3Parser extends ContractIdParser[EMI3] {
    override val InstanceRegex: Regex = "([Cc][A-Za-z0-9]{8})".r

    override val FullRegex: Regex =
      ("^" +
        CountryCode.Regex +
        "(?:-?)" +
        PartyCode.Regex +
        "(?:-?)" +
        InstanceRegex +
        "(?:(?:-?)" +
        CheckDigitRegex +
        ")?$").r

    override val name = "EMI3"

    override def computeCheckDigit(s: String): Char = CheckDigitIso(s)
  }

  implicit object DINParser extends ContractIdParser[DIN] {
    override val InstanceRegex: Regex = "([A-Za-z0-9]{6})".r

    override val FullRegex: Regex =
      ("^" +
        CountryCode.Regex +
        "(?:[*-]?)" +
        PartyCode.Regex +
        "(?:[*-]?)" +
        InstanceRegex +
        "(?:(?:[*-]?)" +
        CheckDigitRegex +
        ")?$").r

    override val name = "DIN SPEC 91286"

    override def computeCheckDigit(s: String): Char = CheckDigitDin(s)
  }
}

@implicitNotFound(msg = "It is not possible to convert ${B} to ${A}")
sealed trait ContractIdConverter[B <: ContractIdStandard, A <: ContractIdStandard]
    extends (ContractId[B] => ContractId[A])

// Scala 3 reports the deprecated ISO<->DIN converters on the enclosing object (synthesized
// module accessors), so the deprecation is silenced here rather than on each converter.
@nowarn("cat=deprecation")
object ContractIdConverter {
  implicit object DINtoEMI3 extends ContractIdConverter[DIN, EMI3] {
    override def apply(b: ContractId[DIN]): ContractId[EMI3] =
      ContractId[EMI3](b.countryCode, b.providerId, "C0" + b.instanceValue + b.checkDigit, None)
  }

  implicit object EMI3toDIN extends ContractIdConverter[EMI3, DIN] {
    override def apply(b: ContractId[EMI3]): ContractId[DIN] =
      if (b.instanceValue.startsWith("C0")) {
        val dinInstance = b.instanceValue.substring(2, 8)
        val dinCheck = b.instanceValue.substring(8, 9).charAt(0)
        ContractId[DIN](b.countryCode, b.providerId, dinInstance, Some(dinCheck))
      } else throw new ContractIdConversionException(s"$b cannot be converted to ${DINParser.name} format")
  }

  @deprecated("Use EMI3 instead of ISO format when converting to DIN", "0.18.0")
  implicit object ISOToDIN extends ContractIdConverter[ISO, DIN] {
    override def apply(b: ContractId[ISO]): ContractId[DIN] =
      if (b.instanceValue.startsWith("00")) {
        val dinInstance = b.instanceValue.substring(2, 8)
        val dinCheck = b.instanceValue.substring(8, 9).charAt(0)
        ContractId[DIN](b.countryCode, b.providerId, dinInstance, Some(dinCheck))
      } else throw new ContractIdConversionException(s"$b cannot be converted to ${DINParser.name} format")
  }

  @deprecated("Use EMI3 instead of ISO format when converting from DIN", "0.18.0")
  implicit object DINtoISO extends ContractIdConverter[DIN, ISO] {
    override def apply(b: ContractId[DIN]): ContractId[ISO] =
      ContractId[ISO](b.countryCode, b.providerId, "00" + b.instanceValue + b.checkDigit, None)
  }

  implicit object EMI3ToISO extends ContractIdConverter[EMI3, ISO] {
    override def apply(b: ContractId[EMI3]): ContractId[ISO] =
      ContractId[ISO](b.countryCode, b.providerId, b.instanceValue, Some(b.checkDigit))
  }

  // ISO and EMI3 share CheckDigitIso over the same payload, so an EMI3-shaped ISO instance
  // keeps its check digit.
  implicit object ISOToEMI3 extends ContractIdConverter[ISO, EMI3] {
    private val EMI3Instance = EMI3Parser.InstanceRegex

    override def apply(b: ContractId[ISO]): ContractId[EMI3] =
      b.instanceValue match {
        case EMI3Instance(_) => ContractId[EMI3](b.countryCode, b.providerId, b.instanceValue, Some(b.checkDigit))
        case _ => throw new ContractIdConversionException(s"$b cannot be converted to ${EMI3Parser.name} format")
      }
  }
}

sealed trait ContractId[T <: ContractIdStandard] {
  def countryCode: CountryCode
  def providerId: ProviderId
  def instanceValue: String
  def checkDigit: Char

  private val normalizedId =
    List(countryCode.toString, providerId.toString, instanceValue, checkDigit.toString).mkString(ContractId.separator)

  override def toString: String = normalizedId

  def toCompactString: String = toCompactStringWithoutCheckDigit + checkDigit
  def toCompactStringWithoutCheckDigit: String = countryCode.toString + providerId.toString + instanceValue

  def partyId: PartyId = PartyId(countryCode, providerId)

  def convertTo[A <: ContractIdStandard](implicit converter: ContractIdConverter[T, A]) = converter(this)
}

object ContractId {

  private val separator = "-"

  private case class ContractIdImpl[T <: ContractIdStandard](
      countryCode: CountryCode,
      providerId: ProviderId,
      instanceValue: String,
      checkDigit: Char
  ) extends ContractId[T]

  private def applyToUpperCase[T <: ContractIdStandard](
      cc: CountryCode,
      providerId: ProviderId,
      instanceValue: String,
      checkDigit: Option[Char]
  )(implicit p: ContractIdParser[T]): ContractId[T] = {
    p.validateInstanceValue(instanceValue)

    val computedCheckDigit = p.computeCheckDigit(cc.toString + providerId.id + instanceValue)
    checkDigit.foreach { c =>
      if (c != computedCheckDigit)
        throw new ValidationException(
          s"Given check digit '$c' is not equal to computed '$computedCheckDigit'",
          ParseFailureReason.CheckDigit
        )
    }

    ContractIdImpl[T](cc, providerId, instanceValue, computedCheckDigit)
  }

  private[mobilityid] def apply[T <: ContractIdStandard](
      countryCode: CountryCode,
      providerId: ProviderId,
      instanceValue: String,
      checkDigit: Option[Char]
  )(implicit p: ContractIdParser[T]): ContractId[T] =
    applyToUpperCase(
      countryCode,
      providerId,
      Ascii.toUpperCase(instanceValue),
      checkDigit.map(Ascii.toUpperCase(_: Char))
    )

  def apply[T <: ContractIdStandard](
      countryCode: String,
      providerId: String,
      instanceValue: String
  )(implicit p: ContractIdParser[T]): ContractId[T] =
    apply(CountryCode(countryCode), ProviderId(providerId), instanceValue, None)

  def apply[T <: ContractIdStandard](
      countryCode: String,
      providerId: String,
      instanceValue: String,
      checkDigit: Char
  )(implicit p: ContractIdParser[T]): ContractId[T] =
    apply(CountryCode(countryCode), ProviderId(providerId), instanceValue, Some(checkDigit))

  /** Parses `s` under the [[SeparatorPolicy.Consistent]] separator policy, the default. */
  def apply[T <: ContractIdStandard](s: String)(implicit p: ContractIdParser[T]): ContractId[T] =
    apply[T](s, SeparatorPolicy.Consistent)

  /** Parses `s` against the standard's format, then rejects its separators when they break `policy`. */
  def apply[T <: ContractIdStandard](s: String, policy: SeparatorPolicy)(implicit
      p: ContractIdParser[T]
  ): ContractId[T] = {
    val Matcher = p.FullRegex

    s match {
      case Matcher(country, prov, instance, check) =>
        if (!followsSeparatorPolicy(s, policy, positions = if (check != null) 3 else 2))
          throw new ValidationException(
            s"$s does not follow the ${policy.name} separator policy for ${p.name}",
            ParseFailureReason.Format
          )
        if (check != null) {
          require(check.length == 1, "check length must equal 1")
          apply(country, prov, instance, check.head)
        } else
          apply(country, prov, instance)
      case x => throw new ValidationException(s"$x is not a valid Contract Id for ${p.name}", ParseFailureReason.Format)
    }
  }

  // The full regex already matched, so the only non-alphanumeric characters left are separators.
  private def followsSeparatorPolicy(s: String, policy: SeparatorPolicy, positions: Int): Boolean =
    policy match {
      case SeparatorPolicy.Lenient => true
      case SeparatorPolicy.Consistent =>
        val separators = separatorsOf(s)
        separators.isEmpty || (separators.length == positions && separators.forall(_ == separators.head))
      case SeparatorPolicy.Compact => separatorsOf(s).isEmpty
    }

  private def separatorsOf(s: String): String =
    s.filterNot(c =>
      (c >= '0' && c <= '9') ||
        (c >= 'A' && c <= 'Z') ||
        (c >= 'a' && c <= 'z')
    )

  /** Like `apply[T](s)`, returning the failure instead of throwing it. */
  def tryParse[T <: ContractIdStandard](s: String)(implicit
      p: ContractIdParser[T]
  ): Either[ParseFailure, ContractId[T]] =
    tryParse[T](s, SeparatorPolicy.Consistent)

  /** Like `tryParse[T](s)`, under the given separator policy. */
  def tryParse[T <: ContractIdStandard](s: String, policy: SeparatorPolicy)(implicit
      p: ContractIdParser[T]
  ): Either[ParseFailure, ContractId[T]] =
    ValidationException.attempt(apply[T](s, policy))

  /** Like `apply[T](s)`, returning `None` instead of throwing. */
  def opt[T <: ContractIdStandard](s: String)(implicit p: ContractIdParser[T]): Option[ContractId[T]] =
    opt[T](s, SeparatorPolicy.Consistent)

  /** Like `opt[T](s)`, under the given separator policy. */
  def opt[T <: ContractIdStandard](s: String, policy: SeparatorPolicy)(implicit
      p: ContractIdParser[T]
  ): Option[ContractId[T]] =
    Try(apply[T](s, policy)).toOption

  def unapply(c: ContractId[?]): Option[(CountryCode, ProviderId, String, Char)] =
    Some((c.countryCode, c.providerId, c.instanceValue, c.checkDigit))

}
