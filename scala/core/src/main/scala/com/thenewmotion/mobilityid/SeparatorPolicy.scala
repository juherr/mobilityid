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
 * How strictly a contract id parser treats the optional separators between country code, provider id, instance and
 * check digit. A rejected input fails with [[ParseFailureReason.Format]].
 */
sealed trait SeparatorPolicy extends Product with Serializable {
  def name: String
}

object SeparatorPolicy {

  /** Any combination of separators the standard's format allows (the default). */
  case object Lenient extends SeparatorPolicy { override val name = "LENIENT" }

  /** No separator at all, or the same separator at every position. */
  case object Consistent extends SeparatorPolicy { override val name = "CONSISTENT" }

  /** No separator at all. */
  case object Compact extends SeparatorPolicy { override val name = "COMPACT" }
}
