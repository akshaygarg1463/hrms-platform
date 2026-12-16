package com.corehr.hrms.auth.internal;

import com.corehr.hrms.platform.TenantInfo;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Issues the access token. Its claims answer "who am I and which company" for every later
 * request, so nothing downstream ever trusts a tenant or employee ID sent by the client.
 * The future AI assistant relies on exactly this: its tools read the employee from the token.
 */
@Service
class TokenService {

    static final String TENANT_ID = "tenant_id";
    static final String TENANT_CODE = "tenant_code";
    static final String EMPLOYEE_ID = "employee_id";
    static final String ROLES = "roles";

    private final JwtEncoder encoder;
    private final JwtProperties props;
    private final Clock clock;

    TokenService(JwtEncoder encoder, JwtProperties props) {
        this.encoder = encoder;
        this.props = props;
        this.clock = Clock.systemUTC();
    }

    TokenResponse issue(AppUser user, TenantInfo tenant) {
        Instant now = clock.instant();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .issuedAt(now)
                .expiresAt(now.plus(props.accessTokenTtl()))
                .subject(user.getId().toString())                // the login (app_user.id)
                .claim(TENANT_ID, tenant.id().toString())
                .claim(TENANT_CODE, tenant.code())
                .claim(ROLES, List.of(user.getRoles()));
        if (user.getEmployeeId() != null) {
            claims.claim(EMPLOYEE_ID, user.getEmployeeId().toString());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new TokenResponse(token, "Bearer", props.accessTokenTtl().toSeconds());
    }
}
