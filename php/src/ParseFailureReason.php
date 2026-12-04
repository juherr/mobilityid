<?php

declare(strict_types=1);

/*
 * This file is part of the Mobility ID library.
 *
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

namespace Juherr\MobilityId;

/**
 * Machine-readable reason of a validation failure, stable across releases and shared with the
 * other ports (the values are the TypeScript codes). A component code is given only when the
 * failing component can be told apart reliably; anything else is `Format`.
 */
enum ParseFailureReason: string
{
    /** The overall shape is not recognized, or the failing part cannot be told apart. */
    case Format = 'format';

    /** ISO 3166-1 alpha-2 country code. */
    case CountryCode = 'country-code';

    /** DIN phone country code. */
    case PhoneCountryCode = 'phone-country-code';

    /** Provider id of a contract id, party code of a party id. */
    case ProviderId = 'provider-id';

    /** Operator id of an EVSE id (ISO or DIN). */
    case OperatorId = 'operator-id';

    /** ISO EVSE id without the `E` id type in front of the power outlet id. */
    case IdType = 'id-type';

    /** Power outlet id of an EVSE id. */
    case PowerOutletId = 'power-outlet-id';

    /** Instance value of a contract id. */
    case Instance = 'instance';

    /** Check digit of a contract id differs from the computed one. */
    case CheckDigit = 'check-digit';

    /** A contract id cannot be converted to the requested standard. */
    case Unconvertible = 'unconvertible';
}
