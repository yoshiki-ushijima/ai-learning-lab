package com.example.dailyreport.security;

import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.domain.UserRole;
import com.example.dailyreport.exception.ApiExceptions;
import com.example.dailyreport.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public AppUser requireCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw ApiExceptions.unauthenticated("認証が必要です。");
        }
        return userRepository.findById(principal.userId())
                .orElseThrow(() -> ApiExceptions.unauthenticated(
                        "セッションの利用者が見つかりません。再度ログインしてください。"
                ));
    }

    public AppUser requireRole(UserRole role) {
        AppUser user = requireCurrentUser();
        if (user.role() != role) {
            throw ApiExceptions.forbidden("この操作を行う権限がありません。");
        }
        return user;
    }
}
