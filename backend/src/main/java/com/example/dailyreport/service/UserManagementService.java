package com.example.dailyreport.service;

import com.example.dailyreport.api.ApiDtos.CreateUserRequest;
import com.example.dailyreport.api.ApiDtos.ManagedUserResponse;
import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.domain.BreakType;
import com.example.dailyreport.domain.UserRole;
import com.example.dailyreport.domain.WorkTimeType;
import com.example.dailyreport.exception.ApiException;
import com.example.dailyreport.exception.ApiExceptions;
import com.example.dailyreport.repository.ManagerGroupPermissionRepository;
import com.example.dailyreport.repository.MasterRepository;
import com.example.dailyreport.repository.UserRepository;
import com.example.dailyreport.security.CurrentUserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class UserManagementService {

    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final MasterRepository masterRepository;
    private final ManagerGroupPermissionRepository managerGroupPermissionRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;

    public UserManagementService(
            CurrentUserService currentUserService,
            UserRepository userRepository,
            MasterRepository masterRepository,
            ManagerGroupPermissionRepository managerGroupPermissionRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy
    ) {
        this.currentUserService = currentUserService;
        this.userRepository = userRepository;
        this.masterRepository = masterRepository;
        this.managerGroupPermissionRepository = managerGroupPermissionRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
    }

    @Transactional(readOnly = true)
    public List<ManagedUserResponse> listUsers() {
        currentUserService.requireRole(UserRole.ADMIN);
        Map<String, List<String>> permissions =
                managerGroupPermissionRepository.findAllGroupIds();
        return userRepository.findAll().stream()
                .map(user -> toResponse(user, permissions.getOrDefault(
                        user.userId(),
                        List.of()
                )))
                .toList();
    }

    @Transactional
    public ManagedUserResponse createUser(CreateUserRequest request) {
        currentUserService.requireRole(UserRole.ADMIN);

        Map<String, String> errors = new LinkedHashMap<>();
        errors.putAll(passwordPolicy.creationErrors(request.password()));
        if (hasForbiddenControl(request.userName())) {
            errors.put("userName", "利用者名に改行や制御文字は使用できません。");
        }
        if (hasForbiddenControl(request.groupName())) {
            errors.put("groupName", "グループ名に改行や制御文字は使用できません。");
        }

        UserRole role = parseRole(request.role(), errors);
        String groupId = trimToNull(request.groupId());
        String groupName = trimToNull(request.groupName());
        String breakTypeId = trimToNull(request.breakTypeId());
        String workTimeTypeId = trimToNull(request.workTimeTypeId());
        BreakType breakType = null;
        WorkTimeType workTimeType = null;
        Map<String, String> knownGroups = knownGroups();

        if (role == UserRole.EMPLOYEE) {
            if (groupId == null) {
                errors.put("groupId", "グループIDを入力してください。");
            }
            if (groupName == null) {
                errors.put("groupName", "グループ名を入力してください。");
            }
            String knownGroupName = groupId == null
                    ? null
                    : knownGroups.get(groupId);
            if (knownGroupName != null && groupName != null
                    && !knownGroupName.equals(groupName)) {
                errors.put(
                        "groupName",
                        "登録済みグループIDの名称は「"
                                + knownGroupName
                                + "」です。"
                );
            }
            if (breakTypeId == null) {
                errors.put("breakTypeId", "休憩区分を選択してください。");
            } else {
                breakType = masterRepository.findBreakType(breakTypeId).orElse(null);
                if (breakType == null || !breakType.enabled()) {
                    errors.put("breakTypeId", "有効な休憩区分を選択してください。");
                }
            }
            if (workTimeTypeId == null) {
                errors.put("workTimeTypeId", "勤務区分を選択してください。");
            } else {
                workTimeType = masterRepository.findWorkTimeType(
                        workTimeTypeId
                ).orElse(null);
                if (workTimeType == null || !workTimeType.enabled()) {
                    errors.put("workTimeTypeId", "有効な勤務区分を選択してください。");
                }
            }
        }

        if (userRepository.existsByEmployeeId(request.employeeId())) {
            errors.put("employeeId", "この社員IDは既に登録されています。");
        }
        if (userRepository.existsByLoginId(request.loginId())) {
            errors.put("loginId", "このログインIDは既に登録されています。");
        }

        List<String> managerGroupIds = role == UserRole.MANAGER
                ? normalizeManagerGroupIds(request.managerGroupIds())
                : List.of();
        if (role == UserRole.MANAGER && !managerGroupIds.isEmpty()) {
            if (!knownGroups.keySet().containsAll(managerGroupIds)) {
                errors.put(
                        "managerGroupIds",
                        "登録済みのグループから閲覧対象を選択してください。"
                );
            }
        }

        if (!errors.isEmpty()) {
            boolean conflicts = errors.containsKey("employeeId")
                    && "この社員IDは既に登録されています。".equals(errors.get("employeeId"))
                    || errors.containsKey("loginId")
                    && "このログインIDは既に登録されています。".equals(errors.get("loginId"));
            if (conflicts && errors.size() == 1
                    || conflicts && errors.size() == 2
                    && errors.containsKey("employeeId")
                    && errors.containsKey("loginId")) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "USER_CONFLICT",
                        "指定された利用者IDは既に登録されています。",
                        errors
                );
            }
            throw ApiExceptions.badRequest("入力内容が不正です。", errors);
        }

        OffsetDateTime now = OffsetDateTime.now();
        AppUser user = new AppUser(
                "U-" + UUID.randomUUID().toString().replace("-", "").substring(0, 18),
                request.employeeId(),
                request.loginId(),
                passwordEncoder.encode(request.password()),
                request.userName().trim(),
                role,
                role == UserRole.EMPLOYEE ? groupId : null,
                role == UserRole.EMPLOYEE ? groupName : null,
                role == UserRole.EMPLOYEE ? breakType.id() : null,
                role == UserRole.EMPLOYEE ? breakType.name() : null,
                role == UserRole.EMPLOYEE ? workTimeType.id() : null,
                role == UserRole.EMPLOYEE ? workTimeType.name() : null,
                now,
                now
        );
        userRepository.insert(user);
        managerGroupPermissionRepository.insertAll(user.userId(), managerGroupIds);
        return toResponse(user, managerGroupIds);
    }

    private UserRole parseRole(String role, Map<String, String> errors) {
        try {
            return UserRole.valueOf(role);
        } catch (IllegalArgumentException | NullPointerException exception) {
            errors.putIfAbsent("role", "ロールが不正です。");
            return UserRole.ADMIN;
        }
    }

    private List<String> normalizeManagerGroupIds(List<String> groupIds) {
        if (groupIds == null) {
            return List.of();
        }
        return groupIds.stream()
                .map(String::trim)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new))
                .stream()
                .sorted()
                .toList();
    }

    private Map<String, String> knownGroups() {
        Map<String, String> groupNames = new LinkedHashMap<>();
        masterRepository.findCurrentGroupCandidates(List.of()).forEach(
                candidate -> groupNames.putIfAbsent(
                        candidate.groupId(),
                        candidate.groupName()
                )
        );
        masterRepository.findHistoricalGroupCandidates(List.of()).forEach(
                candidate -> groupNames.putIfAbsent(
                        candidate.groupId(),
                        candidate.groupName()
                )
        );
        return groupNames;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private boolean hasForbiddenControl(String value) {
        return value != null && value.codePoints().anyMatch(codePoint ->
                codePoint <= 0x1f
                        || codePoint >= 0x7f && codePoint <= 0x9f
                        || codePoint == 0x2028
                        || codePoint == 0x2029
        );
    }

    private ManagedUserResponse toResponse(AppUser user, List<String> managerGroupIds) {
        return new ManagedUserResponse(
                user.userId(),
                user.employeeId(),
                user.loginId(),
                user.employeeName(),
                user.role().name(),
                user.groupId(),
                user.groupName(),
                user.breakTypeId(),
                user.breakTypeName(),
                user.workTimeTypeId(),
                user.workTimeTypeName(),
                List.copyOf(managerGroupIds),
                user.createdAt(),
                user.updatedAt()
        );
    }
}
