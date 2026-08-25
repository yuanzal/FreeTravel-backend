package com.freetravel.api;

import com.freetravel.common.api.Result;
import com.freetravel.common.error.BusinessException;
import com.freetravel.common.error.ErrorCode;
import com.freetravel.modules.user.dto.UserPreferenceDTO;
import com.freetravel.modules.user.service.UserPreferenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Tag(name = "user")
@RestController
@RequestMapping("/api/v1/user")
@RequiredArgsConstructor
public class UserController {

    private final UserPreferenceService preferenceService;

    @Operation(summary = "获取偏好")
    @GetMapping("/preferences")
    public Result<UserPreferenceDTO> getPreferences(Authentication authentication) {
        return Result.ok(preferenceService.get(requireUserId(authentication)));
    }

    @Operation(summary = "更新偏好")
    @PutMapping("/preferences")
    public Result<UserPreferenceDTO> putPreferences(
            Authentication authentication,
            @RequestBody UserPreferenceDTO dto) {
        return Result.ok(preferenceService.put(requireUserId(authentication), dto));
    }

    private Long requireUserId(Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return (Long) authentication.getPrincipal();
    }
}
