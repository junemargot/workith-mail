package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.entity.User;
import com.workith.mail.dto.UserDto;
import com.workith.mail.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "User", description = "사용자 관리 API")
public class UserController {

    private final UserService userService;

    @Autowired
    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    @Operation(summary = "현재 사용자 정보 조회", description = "인증된 사용자의 정보를 조회합니다.")
    public ResponseEntity<ApiResponse<UserDto.Response>> getCurrentUser(
            @AuthenticationPrincipal OAuth2User principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        String email = principal.getAttribute("email");
        User user = userService.findByEmail(email)
                .orElse(null);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.userNotFound")));
        }

        UserDto.Response userDto = userService.toDto(user);
        return ResponseEntity.ok(ApiResponse.success(userDto));
    }

    @GetMapping("/{userId}")
    @Operation(summary = "사용자 정보 조회", description = "특정 사용자의 정보를 조회합니다.")
    @PreAuthorize("hasRole('ADMIN') or #userId.toString() == authentication.principal.getAttribute('sub')")
    public ResponseEntity<ApiResponse<UserDto.Response>> getUser(
            @Parameter(description = "사용자 ID") @PathVariable UUID userId) {
        
        User user = userService.findById(userId)
                .orElse(null);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.userNotFound")));
        }

        UserDto.Response userDto = userService.toDto(user);
        return ResponseEntity.ok(ApiResponse.success(userDto));
    }

    @GetMapping
    @Operation(summary = "사용자 목록 조회", description = "사용자 목록을 페이징하여 조회합니다.")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<UserDto.Response>>> getUsers(
            @Parameter(description = "페이지 번호 (0부터 시작)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "정렬 기준") @RequestParam(defaultValue = "createdAt") String sortBy,
            @Parameter(description = "정렬 방향") @RequestParam(defaultValue = "desc") String sortDir) {

        Sort sort = Sort.by(sortDir.equalsIgnoreCase("desc") ? Sort.Direction.DESC : Sort.Direction.ASC, sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        
        Page<User> users = userService.findAll(pageable);
        Page<UserDto.Response> userDtos = users.map(userService::toDto);
        
        return ResponseEntity.ok(ApiResponse.success(userDtos));
    }

    @GetMapping("/search")
    @Operation(summary = "사용자 검색", description = "이름, 이메일, 사번으로 사용자를 검색합니다.")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    public ResponseEntity<ApiResponse<Page<UserDto.Response>>> searchUsers(
            @Parameter(description = "검색 키워드") @RequestParam String keyword,
            @Parameter(description = "페이지 번호") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        
        Page<User> users = userService.searchUsers(keyword, pageable);
        Page<UserDto.Response> userDtos = users.map(userService::toDto);
        
        return ResponseEntity.ok(ApiResponse.success(userDtos));
    }

    @PostMapping
    @Operation(summary = "사용자 생성", description = "새 사용자를 생성합니다.")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDto.Response>> createUser(
            @Valid @RequestBody UserDto.Request request) {
        
        try {
            User user = userService.createUser(request);
            UserDto.Response userDto = userService.toDto(user);
            
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(I18nUtils.getMessage("api.user.created"), userDto));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @PutMapping("/{userId}")
    @Operation(summary = "사용자 정보 수정", description = "사용자 정보를 수정합니다.")
    @PreAuthorize("hasRole('ADMIN') or #userId.toString() == authentication.principal.getAttribute('sub')")
    public ResponseEntity<ApiResponse<UserDto.Response>> updateUser(
            @Parameter(description = "사용자 ID") @PathVariable UUID userId,
            @Valid @RequestBody UserDto.Request request) {
        
        try {
            User user = userService.updateUser(userId, request);
            UserDto.Response userDto = userService.toDto(user);
            
            return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("api.user.updated"), userDto));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @PatchMapping("/{userId}/deactivate")
    @Operation(summary = "사용자 비활성화", description = "사용자를 비활성화합니다.")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deactivateUser(
            @Parameter(description = "사용자 ID") @PathVariable UUID userId) {
        
        try {
            userService.deactivateUser(userId);
            return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("api.user.deactivated")));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @PatchMapping("/{userId}/activate")
    @Operation(summary = "사용자 활성화", description = "사용자를 활성화합니다.")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> activateUser(
            @Parameter(description = "사용자 ID") @PathVariable UUID userId) {
        
        try {
            userService.activateUser(userId);
            return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("api.user.activated")));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "사용자 삭제", description = "사용자를 삭제합니다.")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteUser(
            @Parameter(description = "사용자 ID") @PathVariable UUID userId) {
        
        try {
            userService.deleteUser(userId);
            return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("api.user.deleted")));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        }
    }
}