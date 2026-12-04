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
package dev.juherr.mobilityid4j;

import org.jspecify.annotations.Nullable;

/**
 * Provider identifier.
 *
 * @param id normalized provider ID value
 */
public record ProviderId(String id) {
    /**
     * Creates and validates a provider identifier.
     */
    public ProviderId {
        id = PartyCode.normalize(id, ParseFailureReason.PROVIDER_ID);
    }

    /**
     * Creates and validates a provider identifier.
     *
     * @param id candidate provider ID
     * @return validated provider ID
     */
    public static ProviderId of(String id) {
        return new ProviderId(id);
    }

    /**
     * Parses a provider identifier.
     *
     * @param id candidate provider ID
     * @return validated provider ID, or {@code null} when invalid
     */
    public static @Nullable ProviderId parse(@Nullable String id) {
        if (id == null) {
            return null;
        }
        try {
            return of(id);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Parses a provider identifier, reporting why it is invalid instead of throwing.
     *
     * @param id candidate provider ID
     * @return the provider ID, or the failure {@link #of(String)} would throw
     */
    public static ParseResult<ProviderId> tryParse(@Nullable String id) {
        return ParseAttempt.attempt(id, ProviderId::of);
    }

    @Override
    public String toString() {
        return id;
    }
}
