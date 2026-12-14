package com.femora.backend.community.service;

import com.femora.backend.entity.User;
import com.femora.backend.entity.UserRole;
import com.femora.backend.repository.UserRepository;
import com.femora.backend.security.UserIdGuard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CommunityAccessService {
    private final UserRepository users;
    public CommunityAccessService(UserRepository users) { this.users = users; }

    public User requireUser() {
        Long id = UserIdGuard.currentUserId();
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
    public User requireAdmin() {
        User user = requireUser();
        if (user.getRole() != UserRole.ADMIN) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return user;
    }
    public User requireModerator() {
        User user = requireUser();
        if (user.getRole() != UserRole.ADMIN && user.getRole() != UserRole.MODERATOR)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return user;
    }
    public User requireOfficialAdmin() {
        User user = requireAdmin();
        if (!user.isOfficial()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return user;
    }
}
