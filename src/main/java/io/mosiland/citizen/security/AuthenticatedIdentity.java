package io.mosiland.citizen.security;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Verified ID-token identity, kept server-side and never included in /api/auth/me. */
public record AuthenticatedIdentity(String issuer, String clientId, String subject,
                                    Map<String,Object> profile) implements Serializable {
    public AuthenticatedIdentity {
        for (String value : new String[]{issuer, clientId, subject})
            if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing verified identity");
        profile = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(profile)));
    }
}
