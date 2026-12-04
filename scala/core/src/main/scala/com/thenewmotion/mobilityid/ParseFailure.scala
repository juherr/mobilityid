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

/**
 * Machine-readable reason of a parse failure, stable across releases: `code` is the same string in every port. A
 * component code is given only when the failing component can be told apart reliably; anything else is `Format`.
 */
sealed abstract class ParseFailureReason(val code: String) extends Product with Serializable

object ParseFailureReason {
  case object Format extends ParseFailureReason("format")
  case object CountryCode extends ParseFailureReason("country-code")
  case object PhoneCountryCode extends ParseFailureReason("phone-country-code")
  case object ProviderId extends ParseFailureReason("provider-id")
  case object OperatorId extends ParseFailureReason("operator-id")
  case object IdType extends ParseFailureReason("id-type")
  case object PowerOutletId extends ParseFailureReason("power-outlet-id")
  case object Instance extends ParseFailureReason("instance")
  case object CheckDigit extends ParseFailureReason("check-digit")
  case object Unconvertible extends ParseFailureReason("unconvertible")
}

/** The message and reason a strict factory would have thrown for an invalid input. */
final case class ParseFailure(message: String, reason: ParseFailureReason)

/** Thrown by the strict factories on an invalid input; `reason` names the failing component. */
final class ValidationException(message: String, val reason: ParseFailureReason)
    extends IllegalArgumentException(message) {
  def toParseFailure: ParseFailure = ParseFailure(getMessage, reason)
}

object ValidationException {

  /** Runs a strict factory, turning only a [[ValidationException]] into a failure. */
  private[mobilityid] def attempt[T](strict: => T): Either[ParseFailure, T] =
    try Right(strict)
    catch { case e: ValidationException => Left(e.toParseFailure) }
}

/** Thrown when a contract id cannot be converted to the requested standard. */
final class ContractIdConversionException(message: String) extends IllegalStateException(message) {
  val reason: ParseFailureReason = ParseFailureReason.Unconvertible
}
