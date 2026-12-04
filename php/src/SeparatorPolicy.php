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
 * How strictly the contract id factories treat the optional separators between country code,
 * provider id, instance and check digit. A rejected input fails with `ParseFailureReason::Format`.
 */
enum SeparatorPolicy: string
{
    /** Any combination of separators the standard's format allows. */
    case Lenient = 'lenient';

    /** No separator at all, or the same separator at every position (the default). */
    case Consistent = 'consistent';

    /** No separator at all. */
    case Compact = 'compact';
}
