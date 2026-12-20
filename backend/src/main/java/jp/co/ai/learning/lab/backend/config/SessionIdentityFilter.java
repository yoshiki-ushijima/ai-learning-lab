package jp.co.ai.learning.lab.backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import jp.co.ai.learning.lab.backend.persistence.repository.UserRepository;
import jp.co.ai.learning.lab.backend.security.AppPrincipal;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** セッションと認証主体の整合性を検証します。 */
public class SessionIdentityFilter extends OncePerRequestFilter {

  public static final String EXPECTED_USER_HEADER = "X-Expected-User-Id";
  private final UserRepository userRepository;

  /** SessionIdentityFilterを初期化します。 */
  public SessionIdentityFilter(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  @Override
  /** フィルター対象外のリクエストか判定します。 */
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = request.getRequestURI();
    return !path.startsWith("/api/")
        || path.equals("/api/auth/login")
        || path.equals("/api/auth/logout")
        || path.equals("/api/auth/csrf");
  }

  @Override
  /** リクエストに対するフィルター処理を実行します。 */
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (!(authentication != null && authentication.getPrincipal() instanceof AppPrincipal principal)) {
      filterChain.doFilter(request, response);
      return;
    }

    var current = userRepository.findById(principal.userId()).orElse(null);
    if (current == null
        || current.getUserRole() != principal.role()
        || !current.getLoginId().equals(principal.getUsername())) {
      reject(request, response, 401, "SESSION_IDENTITY_CHANGED", "認証情報が変更されました。再ログインしてください。");
      return;
    }

    String expectedUserId = request.getHeader(EXPECTED_USER_HEADER);
    if (expectedUserId != null && !expectedUserId.equals(principal.userId())) {
      reject(request, response, 409, "SESSION_USER_CHANGED", "別の利用者へ切り替わりました。画面を再読み込みしてください。");
      return;
    }
    filterChain.doFilter(request, response);
  }

  /** セッション不整合をエラー応答で拒否します。 */
  private void reject(HttpServletRequest request, HttpServletResponse response, int status, String code, String message)
      throws IOException {
    HttpSession session = request.getSession(false);
    if (session != null && status == 401) {
      session.invalidate();
    }
    if (status == 401) {
      SecurityContextHolder.clearContext();
    }
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\"}");
  }
}
