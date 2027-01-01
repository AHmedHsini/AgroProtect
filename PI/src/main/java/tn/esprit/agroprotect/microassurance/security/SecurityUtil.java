package tn.esprit.agroprotect.microassurance.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import tn.esprit.agroprotect.microassurance.exception.ForbiddenException;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Utilitaire pour extraire les informations de sécurité du contexte
 */
@Component
@RequiredArgsConstructor
public class SecurityUtil {

    private final UserLookupService userLookupService;

    /**
     * Récupère l'ID en base de l'utilisateur connecté
     */
    public Long getCurrentUserId() {
        return userLookupService.getUserIdByUuid(getCurrentUserUuid());
    }

    /**
     * Récupère l'UUID de l'utilisateur connecté (nom du principal défini par JwtAuthenticationFilter)
     */
    public String getCurrentUserUuid() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new ForbiddenException("Authentification requise");
        }

        return authentication.getName();
    }

    /**
     * Récupère les rôles de l'utilisateur depuis le token JWT
     */
    public Set<String> getCurrentUserRoles() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(role -> role.replace("ROLE_", ""))
                .collect(Collectors.toSet());
    }

    /**
     * Vérifie si l'utilisateur actuel a un rôle spécifique
     */
    public boolean hasRole(String role) {
        return getCurrentUserRoles().contains(role);
    }

    /**
     * Vérifie si l'utilisateur actuel est un administrateur
     */
    public boolean isAdmin() {
        return hasRole("ADMIN");
    }

    /**
     * Vérifie si l'utilisateur actuel est un expert
     */
    public boolean isExpert() {
        return hasRole("EXPERT");
    }

    /**
     * Vérifie si l'utilisateur actuel est un agriculteur
     */
    public boolean isAgriculteur() {
        return hasRole("AGRICULTEUR");
    }

    /**
     * Vérifie si l'utilisateur actuel peut voir tous les sinistres
     */
    public boolean canViewAllSinistres() {
        return isAdmin() || isExpert();
    }

    /**
     * Vérifie si l'utilisateur actuel peut modifier le statut des sinistres
     */
    public boolean canModifySinistreStatus() {
        return isAdmin() || isExpert();
    }

    /**
     * Vérifie si l'utilisateur actuel peut créer des indemnisations
     */
    public boolean canCreateIndemnisation() {
        return isAdmin();
    }

    /**
     * Vérifie si l'utilisateur actuel peut effectuer des paiements
     */
    public boolean canProcessPayments() {
        return isAdmin();
    }

    /**
     * Vérifie si l'utilisateur actuel est le propriétaire d'un sinistre
     */
    public boolean isOwnerOf(Long createdByUserId) {
        return getCurrentUserId().equals(createdByUserId);
    }

    /**
     * Vérifie si l'utilisateur actuel peut voir un sinistre spécifique
     */
    public boolean canViewSinistre(Long createdByUserId) {
        return canViewAllSinistres() || isOwnerOf(createdByUserId);
    }
}