package com.manager.events_api.domain.user;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.UUID;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;
    private final UserMapper userMapper;

    public UserController(UserService userService, UserMapper userMapper) {
        this.userService = userService;
        this.userMapper = userMapper;
    }

    @PostMapping
    @SecurityRequirements
    public ResponseEntity<UserResponseDTO> create(@RequestBody @Valid UserRequestDTO data, UriComponentsBuilder uriBuilder) {
        User newUser = this.userService.createUser(data);
        UserResponseDTO response = userMapper.toUserResponseDTO(newUser);
        var uri = uriBuilder.path("/api/user/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(uri).body(response);
    }

    @GetMapping
    public Page<UserResponseDTO> findUsers(@RequestParam(required = false) String name, @PageableDefault(
            size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        return userService.findUsers(name, pageable);
    }

    @PutMapping("/{userId}")
    public ResponseEntity<UserResponseDTO> update(@PathVariable UUID userId, @AuthenticationPrincipal User currentUser, @RequestBody @Valid UserUpdateRequestDTO data) {
        User updatedUser = this.userService.updateUser(userId, data, currentUser);
        return ResponseEntity.ok(userMapper.toUserResponseDTO(updatedUser));
    }

    @PatchMapping("/{userId}/role")
    public ResponseEntity<UserResponseDTO> updateRole(
            @PathVariable UUID userId,
            @RequestBody @Valid UserRoleRequestDTO data,
            @AuthenticationPrincipal User currentUser) {
        User updatedUser = userService.updateRole(userId, data.role(), currentUser);
        return ResponseEntity.ok(userMapper.toUserResponseDTO(updatedUser));
    }

    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            @RequestBody @Valid ChangePasswordRequestDTO data,
            @AuthenticationPrincipal User currentUser) {
        userService.changePassword(data, currentUser);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> delete(@PathVariable UUID userId) {
        this.userService.deleteUser(userId);
        return ResponseEntity.noContent().build();
    }


}
