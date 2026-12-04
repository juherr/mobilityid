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

import org.specs2._

import ContractIdStandard._

class ParseFailureReasonSpec extends mutable.Specification {

  private def thrown(f: => Any): ValidationException =
    try {
      f
      throw new AssertionError("expected a ValidationException")
    } catch {
      case e: ValidationException => e
    }

  private def reasonOf(f: => Any): String = thrown(f).reason.code

  private def conversionReasonOf(f: => Any): Option[String] =
    try {
      f
      None
    } catch {
      case e: ContractIdConversionException => Some(e.reason.code)
    }

  private def failureOf[T](result: Either[ParseFailure, T]): ParseFailure =
    result.fold(identity, value => throw new AssertionError(s"expected a failure, got $value"))

  "ParseFailureReason" should {
    "expose the stable codes" in {
      import ParseFailureReason._
      Seq(
        Format,
        CountryCode,
        PhoneCountryCode,
        ProviderId,
        OperatorId,
        IdType,
        PowerOutletId,
        Instance,
        CheckDigit,
        Unconvertible
      ).map(_.code) must_== Seq(
        "format",
        "country-code",
        "phone-country-code",
        "provider-id",
        "operator-id",
        "id-type",
        "power-outlet-id",
        "instance",
        "check-digit",
        "unconvertible"
      )
    }
  }

  "Strict basic identifier factories" should {
    "report country-code" in {
      reasonOf(CountryCode("ZZ")) must_== "country-code"
      reasonOf(CountryCode("N")) must_== "country-code"
    }
    "report phone-country-code" in {
      reasonOf(PhoneCountryCode("+4A")) must_== "phone-country-code"
    }
    "report provider-id" in {
      reasonOf(ProviderId("T|M")) must_== "provider-id"
    }
    "report operator-id for ISO and DIN operators" in {
      reasonOf(OperatorIdIso("ABCD")) must_== "operator-id"
      reasonOf(OperatorIdDin("12A")) must_== "operator-id"
    }
    "keep the existing messages" in {
      thrown(CountryCode("ZZ")).getMessage must_== "Country Code must be valid according to ISO 3166-1 alpha-2"
      thrown(OperatorIdIso("ABCD")).getMessage must_==
        "OperatorId must have a length of 3 and be ASCII letters or digits"
    }
    "stay IllegalArgumentException" in {
      CountryCode("ZZ") must throwA[IllegalArgumentException]
    }
  }

  "Strict contract id factories" should {
    "report check-digit with the existing message" in {
      val e = thrown(ContractId[ISO]("NL-TNM-000122045-X"))
      e.reason.code must_== "check-digit"
      e.getMessage must_== "Given check digit 'X' is not equal to computed 'U'"
    }
    "report country-code" in {
      reasonOf(ContractId[ISO]("ZZ-TNM-000122045")) must_== "country-code"
    }
    "report format with the existing message" in {
      val e = thrown(ContractId[DIN]("NL-TNM-00012"))
      e.reason.code must_== "format"
      e.getMessage must_== "NL-TNM-00012 is not a valid Contract Id for DIN SPEC 91286"
    }
    "report provider-id and instance from parts" in {
      reasonOf(ContractId[ISO]("NL", "T|M", "000122045")) must_== "provider-id"
      reasonOf(ContractId[ISO]("NL", "TNM", "0001")) must_== "instance"
    }
    "report unconvertible on conversions" in {
      val emi3 = ContractId[EMI3]("NL", "TNM", "C10122045")
      conversionReasonOf(emi3.convertTo[DIN]) must beSome("unconvertible")
      emi3.convertTo[DIN] must throwA[IllegalStateException]
    }
    "report unconvertible on the deprecated ISO to DIN conversion" in {
      val iso = ContractId[ISO]("NL", "TNM", "012345678")
      conversionReasonOf(ContractIdConverter.ISOToDIN(iso): @annotation.nowarn("cat=deprecation")) must
        beSome("unconvertible")
    }
  }

  "Check digit functions" should {
    "report format on a malformed payload" in {
      reasonOf(CheckDigitIso("")) must_== "format"
    }
  }

  "Strict EVSE id factories from parts" should {
    "report the reason of the highest priority failure" in {
      reasonOf(EvseId("ZZ", "TNM", "840")) must_== "country-code"
      reasonOf(EvseId("NL", "DEMO", "840")) must_== "operator-id"
      reasonOf(EvseId("NL", "TNM", "84é")) must_== "power-outlet-id"
      reasonOf(EvseId("+49", "AB7", "840")) must_== "operator-id"
    }
    "report the format-specific country reason" in {
      reasonOf(EvseIdIso("1", "TNM", "840")) must_== "country-code"
      reasonOf(EvseIdDin("NL", "810", "000")) must_== "phone-country-code"
    }
  }

  "EvseIdIso diagnosis" should {
    def reason(raw: String) = failureOf(EvseIdIso.tryParse(raw)).reason.code

    "report operator-id" in { reason("FR*DEMO*E1") must_== "operator-id" }
    "report id-type" in { reason("NL*TNM*840*6487") must_== "id-type" }
    "report country-code" in {
      Seq("ZZ*TNM*E840", "F1*TNM*E840", "ZZ*TNM*840").map(reason) must_== Seq.fill(3)("country-code")
    }
    "report power-outlet-id" in {
      Seq("NL*TNM*E", "NL*TNM*E" + "7" * 32, "NL*TNM*E84é").map(reason) must_== Seq.fill(3)("power-outlet-id")
    }
    "report format" in {
      Seq("NLDEMOE1", "NL*TNM", "NLTNM*E84é", "DEAB7E840*6487*1é", "NL*TNME" + "7" * 32 + "*1", "")
        .map(reason) must_== Seq.fill(6)("format")
    }
    "use the CountryCode message when only the country is unknown" in {
      failureOf(EvseIdIso.tryParse("ZZ*TNM*E840")).message must_==
        "Country Code must be valid according to ISO 3166-1 alpha-2"
    }
    "use the ISO EVSE message when the pattern does not match" in {
      failureOf(EvseIdIso.tryParse("NL*TNM*840*6487")).message must_== "Invalid ISO EVSE ID: NL*TNM*840*6487"
    }
    "parse a valid id" in {
      EvseIdIso.tryParse("DE*AB7*E840*6487") must beRight(EvseIdIso("DE", "AB7", "840*6487"))
    }
  }

  "EvseIdDin diagnosis" should {
    def reason(raw: String) = failureOf(EvseIdDin.tryParse(raw)).reason.code

    "report phone-country-code" in { reason("+4A*810*000") must_== "phone-country-code" }
    "report operator-id" in { reason("+49*AB7*840") must_== "operator-id" }
    "report power-outlet-id" in { reason("+49*810*00A") must_== "power-outlet-id" }
    "report format" in {
      Seq("+49810000", "+49810*000*00A", "+49*8100001*438").map(reason) must_== Seq.fill(3)("format")
    }
    "use the DIN EVSE message" in {
      failureOf(EvseIdDin.tryParse("+49*AB7*840")).message must_== "Invalid DIN EVSE ID: +49*AB7*840"
    }
    "parse a valid id" in {
      EvseIdDin.tryParse("+49*810*000*438") must beRight(EvseIdDin("+49", "810", "000*438"))
    }
  }

  "EvseId diagnosis" should {
    def reason(raw: String) = failureOf(EvseId.tryParse(raw)).reason.code

    "report format" in {
      Seq("DEAB7E840*6487*1é", "+49810*000*00A", "*NL*TNM*E840").map(reason) must_== Seq.fill(3)("format")
    }
    "report the ISO reason for a leading letter" in {
      reason("FR*DEMO*E1") must_== "operator-id"
      reason("NL*TNM*840*6487") must_== "id-type"
    }
    "report the DIN reason for a leading + or digit" in {
      reason("+49*AB7*840") must_== "operator-id"
      reason("49*810*00A") must_== "power-outlet-id"
    }
    "carry both messages" in {
      failureOf(EvseId.tryParse("NL*TNM*840*6487")).message must_==
        "Invalid EVSE ID: NL*TNM*840*6487 (ISO: Invalid ISO EVSE ID: NL*TNM*840*6487; " +
        "DIN: Invalid DIN EVSE ID: NL*TNM*840*6487)"
    }
    "parse ISO then DIN" in {
      EvseId.tryParse("DE*AB7*E840*6487") must beRight(EvseIdIso("DE", "AB7", "840*6487"): EvseId)
      EvseId.tryParse("+49*810*000*438") must beRight(EvseIdDin("+49", "810", "000*438"): EvseId)
    }
  }
}
