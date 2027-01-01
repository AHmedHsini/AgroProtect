package tn.esprit.agroprotect.microassurance.security;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tn.esprit.agroprotect.identity.entity.User;
import tn.esprit.agroprotect.identity.repository.UserRepository;
import tn.esprit.agroprotect.microassurance.exception.ForbiddenException;

/**
 * Resolves the authenticated user's UUID to the database ID.
 * Both modules run in the same application, so the identity repository is used directly.
 */
@Component
@RequiredArgsConstructor
public class UserLookupService {

    private final UserRepository userRepository;

    public Long getUserIdByUuid(String userUuid) {
        return userRepository.findActiveByUuid(userUuid)
                .map(User::getId)
                .orElseThrow(() -> new ForbiddenException("Utilisateur inconnu ou inactif"));
    }
}
