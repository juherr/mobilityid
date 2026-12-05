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

import ContractIdStandard.{DIN, EMI3, ISO}
import SeparatorPolicy.{Compact, Consistent, Lenient}

class ContractIdSeparatorPolicySpec extends mutable.Specification {

  /** `None` means the input parses; otherwise the reason of the failure. */
  private type Outcome = Option[ParseFailureReason]

  private val parses: Outcome = None
  private val format: Outcome = Some(ParseFailureReason.Format)
  private val checkDigit: Outcome = Some(ParseFailureReason.CheckDigit)

  private case class Row(input: String, lenient: Outcome, consistent: Outcome, compact: Outcome) {
    def expected(policy: SeparatorPolicy): Outcome = policy match {
      case Lenient => lenient
      case Consistent => consistent
      case Compact => compact
    }
  }

  // Shared cross-port matrix (#127); the ISO and EMI3 rows apply to both standards.
  private val isoAndEmi3Vectors = Seq(
    Row("NL-TNM-C00122045-K", parses, parses, format),
    Row("NLTNMC00122045K", parses, parses, parses),
    Row("NLTNMC00122045", parses, parses, parses),
    Row("NL-TNM-C00122045", parses, parses, format),
    Row("nl-tnm-c00122045-k", parses, parses, format),
    Row("NL-TNM-C00122045K", parses, format, format),
    Row("NL-TNMC00122045-K", parses, format, format),
    Row("NLTNMC00122045-K", parses, format, format),
    Row("NL-TNMC00122045K", parses, format, format),
    Row("NLTNM-C00122045", parses, format, format),
    Row("NL-TNMC00122045X", checkDigit, format, format),
    Row("NL-TNM-C00122045-X", checkDigit, checkDigit, format),
    Row("NL-TNM-C00122045-", format, format, format),
    Row("NL*TNM*C00122045*K", format, format, format)
  )

  private val dinVectors = Seq(
    Row("NL*TNM*122045*0", parses, parses, format),
    Row("NL-TNM-122045-0", parses, parses, format),
    Row("NLTNM1220450", parses, parses, parses),
    Row("NL*TNM*122045", parses, parses, format),
    Row("NL*TNM-122045*0", parses, format, format),
    Row("NL*TNM122045*0", parses, format, format)
  )

  private def followMatrix[T <: ContractIdStandard](rows: Seq[Row], policy: SeparatorPolicy, rendered: String)(
      implicit p: ContractIdParser[T]
  ) =
    foreach(rows) { v =>
      v.expected(policy) match {
        case None =>
          ContractId[T](v.input, policy).toString must_== rendered
          ContractId.opt[T](v.input, policy).map(_.toString) must beSome(rendered)
          ContractId.tryParse[T](v.input, policy).map(_.toString) must beRight(rendered)
        case Some(reason) =>
          val failure = ContractId.tryParse[T](v.input, policy)
          ContractId[T](v.input, policy) must throwA[ValidationException].like { case e: ValidationException =>
            e.reason must_== reason
          }
          ContractId.opt[T](v.input, policy) must beNone
          failure.left.map(_.reason) must beLeft(reason)
          // Only a rejection by the policy itself carries the policy message.
          if (v.lenient != v.expected(policy))
            failure.left.map(_.message) must
              beLeft(s"${v.input} does not follow the ${policy.name} separator policy for ${p.name}")
          else failure.left.map(_.message.contains("separator policy")) must beLeft(false)
      }
    }

  "ContractId separator policy" >> {
    Seq(Lenient, Consistent, Compact).foreach { policy =>
      s"apply the ${policy.name} policy to ISO 15118-1 contract ids" in
        followMatrix[ISO](isoAndEmi3Vectors, policy, "NL-TNM-C00122045-K")
      s"apply the ${policy.name} policy to EMI3 contract ids" in
        followMatrix[EMI3](isoAndEmi3Vectors, policy, "NL-TNM-C00122045-K")
      s"apply the ${policy.name} policy to DIN SPEC 91286 contract ids" in
        followMatrix[DIN](dinVectors, policy, "NL-TNM-122045-0")
    }

    "name each policy in upper case" in {
      Seq(Lenient, Consistent, Compact).map(_.name) must_== Seq("LENIENT", "CONSISTENT", "COMPACT")
    }

    "apply the CONSISTENT policy in the single-argument entry points" in {
      ContractId[ISO]("NL-TNMC00122045K") must throwA[ValidationException].like { case e: ValidationException =>
        e.reason must_== ParseFailureReason.Format
        e.getMessage must_== "NL-TNMC00122045K does not follow the CONSISTENT separator policy for ISO 15118-1"
      }
      ContractId.opt[EMI3]("NLTNMC00122045-K") must beNone
      ContractId.tryParse[DIN]("NL*TNM-122045*0").left.map(_.message) must
        beLeft("NL*TNM-122045*0 does not follow the CONSISTENT separator policy for DIN SPEC 91286")
      ContractId[ISO]("NL-TNM-C00122045").toString must_== "NL-TNM-C00122045-K"
      ContractId.opt[EMI3]("NLTNMC00122045K").map(_.toString) must beSome("NL-TNM-C00122045-K")
      ContractId.tryParse[ISO]("NL-TNM-C00122045-K").map(_.toString) must beRight("NL-TNM-C00122045-K")
      ContractId.tryParse[DIN]("NL*TNM*122045*0").map(_.toString) must beRight("NL-TNM-122045-0")
    }

    "keep the old behaviour under an explicit LENIENT policy" in {
      ContractId[ISO]("NL-TNMC00122045K", Lenient).toString must_== "NL-TNM-C00122045-K"
      ContractId.opt[EMI3]("NLTNMC00122045-K", Lenient).map(_.toString) must beSome("NL-TNM-C00122045-K")
      ContractId.tryParse[DIN]("NL*TNM-122045*0", Lenient).map(_.toString) must beRight("NL-TNM-122045-0")
    }
  }
}
