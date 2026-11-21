package com.example.dailyreport.service;

import com.example.dailyreport.api.ApiDtos.BreakPeriodResponse;
import com.example.dailyreport.api.ApiDtos.BreakTypeResponse;
import com.example.dailyreport.api.ApiDtos.EmployeeOptionResponse;
import com.example.dailyreport.api.ApiDtos.GroupOptionResponse;
import com.example.dailyreport.api.ApiDtos.HolidayTypeResponse;
import com.example.dailyreport.api.ApiDtos.MasterDataResponse;
import com.example.dailyreport.api.ApiDtos.MasterOptionResponse;
import com.example.dailyreport.api.ApiDtos.WorkTimeTypeResponse;
import com.example.dailyreport.domain.AppUser;
import com.example.dailyreport.domain.UserRole;
import com.example.dailyreport.repository.ManagerGroupPermissionRepository;
import com.example.dailyreport.repository.MasterRepository;
import com.example.dailyreport.repository.UserRepository;
import com.example.dailyreport.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MasterDataService {

    private final CurrentUserService currentUserService;
    private final MasterRepository masterRepository;
    private final UserRepository userRepository;
    private final ManagerGroupPermissionRepository managerGroupPermissionRepository;

    public MasterDataService(
            CurrentUserService currentUserService,
            MasterRepository masterRepository,
            UserRepository userRepository,
            ManagerGroupPermissionRepository managerGroupPermissionRepository
    ) {
        this.currentUserService = currentUserService;
        this.masterRepository = masterRepository;
        this.userRepository = userRepository;
        this.managerGroupPermissionRepository = managerGroupPermissionRepository;
    }

    @Transactional(readOnly = true)
    public MasterDataResponse getMasterData() {
        AppUser user = currentUserService.requireCurrentUser();

        List<GroupOptionResponse> groups = switch (user.role()) {
            case EMPLOYEE -> List.of();
            case MANAGER -> managerGroups(user.userId());
            case ADMIN -> allGroups();
        };

        List<EmployeeOptionResponse> employees = switch (user.role()) {
            case EMPLOYEE -> List.of();
            case MANAGER -> managerEmployees(user.userId());
            case ADMIN -> userRepository.findAllEmployees().stream()
                    .map(this::toEmployeeOption)
                    .toList();
        };

        return new MasterDataResponse(
                masterRepository.findEnabledProjects().stream()
                        .map(option -> new MasterOptionResponse(
                                option.id(), option.name(), option.displayOrder(), option.enabled()
                        ))
                        .toList(),
                masterRepository.findEnabledWorkCategories().stream()
                        .map(option -> new MasterOptionResponse(
                                option.id(), option.name(), option.displayOrder(), option.enabled()
                        ))
                        .toList(),
                masterRepository.findAllHolidayTypes().stream()
                        .map(type -> new HolidayTypeResponse(
                                type.code(),
                                type.code(),
                                type.name(),
                                type.requiresWorkTime(),
                                type.allowsWorkItems(),
                                type.displayOrder(),
                                type.enabled()
                        ))
                        .toList(),
                masterRepository.findBreakTypes().stream()
                        .map(type -> new BreakTypeResponse(
                                type.id(),
                                type.name(),
                                type.displayOrder(),
                                type.enabled(),
                                type.periods().stream()
                                        .map(period -> new BreakPeriodResponse(
                                                period.startMinutes(),
                                                period.endMinutes()
                                        ))
                                        .toList()
                        ))
                        .toList(),
                masterRepository.findWorkTimeTypes().stream()
                        .map(type -> new WorkTimeTypeResponse(
                                type.id(),
                                type.name(),
                                type.regularStartMinutes(),
                                type.regularEndMinutes(),
                                type.nightStartMinutes(),
                                type.nightEndMinutes(),
                                type.displayOrder(),
                                type.enabled()
                        ))
                        .toList(),
                groups,
                employees
        );
    }

    private List<GroupOptionResponse> allGroups() {
        return resolveGroups(null);
    }

    private List<GroupOptionResponse> managerGroups(String managerUserId) {
        List<String> permittedGroupIds = managerGroupPermissionRepository.findGroupIds(managerUserId);
        if (permittedGroupIds.isEmpty()) {
            return List.of();
        }
        return resolveGroups(Set.copyOf(permittedGroupIds));
    }

    private List<EmployeeOptionResponse> managerEmployees(String managerUserId) {
        List<String> permittedGroupIds = managerGroupPermissionRepository.findGroupIds(managerUserId);
        if (permittedGroupIds.isEmpty()) {
            return List.of();
        }
        return userRepository.findEmployeesInGroups(permittedGroupIds).stream()
                .map(this::toEmployeeOption)
                .toList();
    }

    private List<GroupOptionResponse> resolveGroups(Set<String> permittedGroupIds) {
        List<String> queryIds = permittedGroupIds == null ? List.of() : List.copyOf(permittedGroupIds);
        List<MasterRepository.CurrentGroupCandidate> current =
                masterRepository.findCurrentGroupCandidates(queryIds);
        List<MasterRepository.HistoricalGroupCandidate> historical =
                masterRepository.findHistoricalGroupCandidates(queryIds);

        Map<String, MasterRepository.CurrentGroupCandidate> currentNames = current.stream()
                .collect(Collectors.toMap(
                        MasterRepository.CurrentGroupCandidate::groupId,
                        candidate -> candidate,
                        this::newerCurrentCandidate,
                        LinkedHashMap::new
                ));
        Map<String, MasterRepository.HistoricalGroupCandidate> historicalNames = historical.stream()
                .collect(Collectors.toMap(
                        MasterRepository.HistoricalGroupCandidate::groupId,
                        candidate -> candidate,
                        this::newerHistoricalCandidate,
                        LinkedHashMap::new
                ));

        Set<String> groupIds = currentNames.keySet().stream()
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
        groupIds.addAll(historicalNames.keySet());
        List<GroupOptionResponse> groups = new ArrayList<>();
        for (String groupId : groupIds) {
            String name = currentNames.containsKey(groupId)
                    ? currentNames.get(groupId).groupName()
                    : historicalNames.get(groupId).groupName();
            groups.add(new GroupOptionResponse(groupId, name));
        }
        return groups.stream()
                .sorted(Comparator.comparing(GroupOptionResponse::id))
                .toList();
    }

    private MasterRepository.CurrentGroupCandidate newerCurrentCandidate(
            MasterRepository.CurrentGroupCandidate left,
            MasterRepository.CurrentGroupCandidate right
    ) {
        int updated = right.updatedAt().compareTo(left.updatedAt());
        if (updated != 0) {
            return updated > 0 ? right : left;
        }
        return left.userId().compareTo(right.userId()) <= 0 ? left : right;
    }

    private MasterRepository.HistoricalGroupCandidate newerHistoricalCandidate(
            MasterRepository.HistoricalGroupCandidate left,
            MasterRepository.HistoricalGroupCandidate right
    ) {
        int date = right.reportDate().compareTo(left.reportDate());
        if (date != 0) {
            return date > 0 ? right : left;
        }
        return left.reportId().compareTo(right.reportId()) <= 0 ? left : right;
    }

    private EmployeeOptionResponse toEmployeeOption(AppUser user) {
        return new EmployeeOptionResponse(
                user.userId(),
                user.employeeId(),
                user.employeeName(),
                user.groupId(),
                user.groupName()
        );
    }
}
