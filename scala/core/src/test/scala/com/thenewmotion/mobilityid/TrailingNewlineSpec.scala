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

import com.thenewmotion.mobilityid.{ParseFailureReason => Reason}

import ContractIdStandard.{DIN, EMI3, ISO}

/**
 * A valid identifier followed by "\n" is rejected with the reason of the part it ends. Full-match extractors already
 * require the whole input; the vectors are shared with every port and pin the PHP fix, where a bare `$` also matched
 * before a final newline (#131).
 */
class TrailingNewlineSpec extends mutable.Specification {

  private def reasonOf(strict: => Any) = ValidationException.attempt(strict).left.map(_.reason)

  "A valid identifier followed by a newline" should {

    "be rejected by the basic identifier factories" in {
      reasonOf(CountryCode("NL\n")) must beLeft[Reason](Reason.CountryCode)
      reasonOf(PhoneCountryCode("+49\n")) must beLeft[Reason](Reason.PhoneCountryCode)
      reasonOf(ProviderId("TNM\n")) must beLeft[Reason](Reason.ProviderId)
      reasonOf(OperatorIdIso("TNM\n")) must beLeft[Reason](Reason.OperatorId)
      reasonOf(OperatorIdDin("810\n")) must beLeft[Reason](Reason.OperatorId)
      PartyId.tryParse("NL-TNM\n").left.map(_.reason) must beLeft[Reason](Reason.Format)
    }

    "be rejected by the contract id parsers, whatever the separator policy" in {
      reasonOf(ContractId[ISO]("NL-TNM-000122045-U\n")) must beLeft[Reason](Reason.Format)
      reasonOf(ContractId[ISO]("NL-TNM-000122045-U\n", SeparatorPolicy.Lenient)) must beLeft[Reason](Reason.Format)
      reasonOf(ContractId[EMI3]("NL-TNM-C00122045-K\n")) must beLeft[Reason](Reason.Format)
      reasonOf(ContractId[EMI3]("NL-TNM-C00122045-K\n", SeparatorPolicy.Lenient)) must beLeft[Reason](
        Reason.Format
      )
      reasonOf(ContractId[DIN]("NL-TNM-012204-5\n")) must beLeft[Reason](Reason.Format)
      reasonOf(ContractId[DIN]("NL-TNM-012204-5\n", SeparatorPolicy.Lenient)) must beLeft[Reason](Reason.Format)
      reasonOf(ContractId[ISO]("NL", "TNM", "000122045\n")) must beLeft[Reason](Reason.Instance)
    }

    "be rejected by the EVSE id parsers and factories" in {
      EvseIdIso.tryParse("NL*TNM*E840\n").left.map(_.reason) must beLeft[Reason](Reason.PowerOutletId)
      EvseIdDin.tryParse("+49*810*000\n").left.map(_.reason) must beLeft[Reason](Reason.PowerOutletId)
      EvseId.tryParse("NL*TNM*E840\n").left.map(_.reason) must beLeft[Reason](Reason.PowerOutletId)
      EvseId.tryParse("+49*810*000\n").left.map(_.reason) must beLeft[Reason](Reason.PowerOutletId)
      reasonOf(EvseId("NL", "TNM", "840\n")) must beLeft[Reason](Reason.PowerOutletId)
      reasonOf(EvseId("+49", "810", "000\n")) must beLeft[Reason](Reason.PowerOutletId)
    }

    "name the DIN segment a newline ends, even after an overlong digit run" in {
      EvseIdDin.tryParse("+4981\n*810*000").left.map(_.reason) must beLeft[Reason](Reason.PhoneCountryCode)
      EvseIdDin.tryParse("+49*8100001\n*000").left.map(_.reason) must beLeft[Reason](Reason.OperatorId)
    }

    "be rejected by the check digit algorithms" in {
      CheckDigitIso("NLTNM00012204\n") must throwA[IllegalArgumentException]
      CheckDigitDin("NLTNM01220\n") must throwA[Exception]
    }
  }
}
