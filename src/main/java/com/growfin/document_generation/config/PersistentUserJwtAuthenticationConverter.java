package com.growfin.document_generation.config;

import com.growfin.document_generation.entity.UserAccount;
import com.growfin.document_generation.exception.UserNotFoundException;
import com.growfin.document_generation.repository.UserAccountRepository;
import java.util.ArrayList;
import java.util.Collection;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

/** Resolves current database roles for every JWT request so deleted users lose access immediately. */
@Component
public class PersistentUserJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserAccountRepository userRepository;
    private final JwtGrantedAuthoritiesConverter scopeAuthorities = new JwtGrantedAuthoritiesConverter();

    public PersistentUserJwtAuthenticationConverter(UserAccountRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UserAccount account = userRepository.findByUsername(jwt.getSubject())
                .orElseThrow(() -> new InvalidBearerTokenException("The account is no longer available"));
        Collection<GrantedAuthority> authorities = new ArrayList<>();
        Collection<GrantedAuthority> scopes = scopeAuthorities.convert(jwt);
        if (scopes != null) {
            authorities.addAll(scopes);
        }
        authorities.add(new SimpleGrantedAuthority("ROLE_" + account.getRole().name()));
        return new JwtAuthenticationToken(jwt, authorities, account.getUsername());
    }
}
