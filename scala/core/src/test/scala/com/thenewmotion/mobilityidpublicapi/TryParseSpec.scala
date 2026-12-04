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

// Outside the `mobilityid` package on purpose: only the public API is reachable from here.
package com.thenewmotion.mobilityidpublicapi

import org.specs2._

import com.thenewmotion.mobilityid._

import ContractIdStandard._

class TryParseSpec extends mutable.Specification {

  private def thrown(f: => Any): ValidationException =
    try {
      f
      throw new AssertionError("expected a ValidationException")
    } catch {
      case e: ValidationException => e
    }

  private def failureOf[T](result: Either[ParseFailure, T]): ParseFailure =
    result.fold(identity, value => throw new AssertionError(s"expected a failure, got $value"))

  private def sameAsStrict[T](result: Either[ParseFailure, T], strict: => Any) =
    failureOf(result) must_== thrown(strict).toParseFailure

  "tryParse" should {
    "return the value on success" in {
      CountryCode.tryParse("nl").map(_.toString) must beRight("NL")
      PhoneCountryCode.tryParse("+49").map(_.toString) must beRight("+49")
      ProviderId.tryParse("tnm").map(_.toString) must beRight("TNM")
      OperatorIdIso.tryParse("ab7").map(_.toString) must beRight("AB7")
      OperatorIdDin.tryParse("810").map(_.toString) must beRight("810")
      PartyId.tryParse("NL*TNM").map(_.toString) must beRight("NL-TNM")
      ContractId.tryParse[ISO]("NLTNM000122045").map(_.toString) must beRight("NL-TNM-000122045-U")
      EvseIdIso.tryParse("DE*AB7*E840*6487") must beRight(EvseIdIso("DE", "AB7", "840*6487"))
      EvseIdDin.tryParse("+49*810*000*438") must beRight(EvseIdDin("+49", "810", "000*438"))
      EvseId.tryParse("+49*810*000*438") must beRight(EvseIdDin("+49", "810", "000*438"): EvseId)
      EvseId.tryParse("DE*AB7*E840*6487") must beRight(EvseIdIso("DE", "AB7", "840*6487"): EvseId)
    }

    "accept what the strict parsers accept" in {
      CountryCode.tryParse("NL") must beRight(CountryCode("NL"))
      PhoneCountryCode.tryParse("+31") must beRight(PhoneCountryCode("+31"))
      ProviderId.tryParse("TNM") must beRight(ProviderId("TNM"))
      OperatorIdIso.tryParse("TNM") must beRight(OperatorIdIso("TNM"))
      OperatorIdDin.tryParse("456") must beRight(OperatorIdDin("456"))
      PartyId.tryParse("NL-TNM") must beRight(PartyId(CountryCode("NL"), ProviderId("TNM")))
      ContractId.tryParse[ISO]("NL-TNM-000722345-X") must beRight(ContractId[ISO]("NL-TNM-000722345-X"))
      ContractId.tryParse[DIN]("NL-TNM-722345-8") must beRight(ContractId[DIN]("NL-TNM-722345-8"))
      ContractId.tryParse[EMI3]("NL-TNM-C00722345-N") must beRight(ContractId[EMI3]("NL-TNM-C00722345-N"))
      EvseId.tryParse("NL*TNM*E840*6487") must beRight(EvseIdIso("NL", "TNM", "840*6487"): EvseId)
      EvseIdIso.tryParse("NL*TNM*E840*6487") must beRight(EvseIdIso("NL", "TNM", "840*6487"))
      EvseIdDin.tryParse("+49*810*000*438") must beRight(EvseIdDin("+49", "810", "000*438"))
    }

    "fail with the message and reason of the strict factory" in {
      sameAsStrict(CountryCode.tryParse("ZZ"), CountryCode("ZZ"))
      sameAsStrict(PhoneCountryCode.tryParse("+4A"), PhoneCountryCode("+4A"))
      sameAsStrict(ProviderId.tryParse("T|M"), ProviderId("T|M"))
      sameAsStrict(OperatorIdIso.tryParse("ABCD"), OperatorIdIso("ABCD"))
      sameAsStrict(OperatorIdDin.tryParse("12A"), OperatorIdDin("12A"))
      sameAsStrict(PartyId.tryParse("XY-TNM"), CountryCode("XY"))
      sameAsStrict(ContractId.tryParse[ISO]("NL-TNM-000122045-X"), ContractId[ISO]("NL-TNM-000122045-X"))
      sameAsStrict(ContractId.tryParse[ISO]("ZZ-TNM-000122045"), ContractId[ISO]("ZZ-TNM-000122045"))
      sameAsStrict(ContractId.tryParse[DIN]("NL-TNM-00012"), ContractId[DIN]("NL-TNM-00012"))
    }
  }

  "tryParse on basic identifiers" should {
    def reason[T](result: Either[ParseFailure, T]) = failureOf(result).reason

    "report the failing component" in {
      reason(CountryCode.tryParse("ZZ")) must_== ParseFailureReason.CountryCode
      reason(CountryCode.tryParse("N")) must_== ParseFailureReason.CountryCode
      reason(PhoneCountryCode.tryParse("+4A")) must_== ParseFailureReason.PhoneCountryCode
      reason(ProviderId.tryParse("T|M")) must_== ParseFailureReason.ProviderId
      reason(OperatorIdIso.tryParse("ABCD")) must_== ParseFailureReason.OperatorId
      reason(OperatorIdDin.tryParse("12A")) must_== ParseFailureReason.OperatorId
    }
    "report country-code, provider-id or format on a party id" in {
      reason(PartyId.tryParse("XY-TNM")) must_== ParseFailureReason.CountryCode
      reason(PartyId.tryParse("NL")) must_== ParseFailureReason.Format
    }
    "name the party id on a format failure" in {
      failureOf(PartyId.tryParse("NL")).message must_== "Invalid party ID: NL"
    }
  }

  "ContractId.tryParse" should {
    "report check-digit with the existing message" in {
      failureOf(ContractId.tryParse[ISO]("NL-TNM-000122045-X")) must_==
        ParseFailure("Given check digit 'X' is not equal to computed 'U'", ParseFailureReason.CheckDigit)
    }
    "report country-code" in {
      failureOf(ContractId.tryParse[ISO]("ZZ-TNM-000122045")).reason must_== ParseFailureReason.CountryCode
    }
    "report format with the existing message" in {
      failureOf(ContractId.tryParse[DIN]("NL-TNM-00012")) must_==
        ParseFailure("NL-TNM-00012 is not a valid Contract Id for DIN SPEC 91286", ParseFailureReason.Format)
    }
  }

  "EvseIdIso.tryParse" should {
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
      failureOf(EvseIdIso.tryParse("ZZ*TNM*E840")) must_== thrown(CountryCode("ZZ")).toParseFailure
    }
    "use the ISO EVSE message when the pattern does not match" in {
      failureOf(EvseIdIso.tryParse("NL*TNM*840*6487")).message must_== "Invalid ISO EVSE ID: NL*TNM*840*6487"
    }
  }

  "EvseIdDin.tryParse" should {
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
  }

  "EvseId.tryParse" should {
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
  }

  "Optional EVSE parsers" should {
    "return None on a well formed id with an unknown country" in {
      EvseIdIso("XX*TNM*E1") must beNone
      EvseId("XX*TNM*E1") must beNone
    }
  }
}
