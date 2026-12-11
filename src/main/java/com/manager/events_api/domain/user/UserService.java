package com.manager.events_api.domain.user;

import com.manager.events_api.infra.exceptions.BusinessException;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

import static com.manager.events_api.domain.user.Role.ADMIN;
import org.springframework.http.HttpStatus;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    public User createUser(UserRequestDTO data) {
        String email = normalizeEmail(data.email());
        ensureEmailIsAvailable(email);

        User newUser = new User();
        newUser.setName(data.name().trim());
        newUser.setEmail(email);
        newUser.setPassword(passwordEncoder.encode(data.password()));
        newUser.setRole(Role.CUSTOMER);

        return userRepository.save(newUser);
    }

    private void ensureEmailIsAvailable(String data) {
        boolean exists = userRepository.existsByEmailIgnoreCase(data);
        if (exists) {
            throw new BusinessException("An account with this email already exists", HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS");
        }

    }

    public static String normalizeEmail(String email) { return email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT); }

    public Page<UserResponseDTO> findUsers(String name, Pageable pageable) {
        Page<User> users;
        if (name == null || name.isBlank()) {
            users = userRepository.findAll(pageable);
        } else {
            users = userRepository.findByNameContainingIgnoreCase(name.trim(), pageable);
        }
        return users.map(userMapper::toUserResponseDTO);
    }

    @Transactional
    public User updateUser(UUID userId, @Valid UserUpdateRequestDTO data, User currentUser) {
        if (!currentUser.getId().equals(userId)
                && currentUser.getRole() != ADMIN) {

            throw new BusinessException(
                    "You do not have permission to update this user");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("User not found", HttpStatus.NOT_FOUND, "USER_NOT_FOUND"));
        ensureEmailIsAvailableInUpdate(data.email(), userId);
        userMapper.updateUserFromDTO(data, user);
        return userRepository.save(user);
    }

    @Transactional
    public User updateRole(UUID id, Role newRole, User currentUser) {
        if (currentUser.getRole() != ADMIN) {
            throw new BusinessException("Only administrators can change user roles");
        }
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("User not found", HttpStatus.NOT_FOUND, "USER_NOT_FOUND"));
        if (id.equals(currentUser.getId())) {
            throw new BusinessException("Admin cannot change their own role");
        }
        user.setRole(newRole);
        return userRepository.save(user);
    }

    @Transactional
    public void changePassword(ChangePasswordRequestDTO data, User currentUser) {
        if (!passwordEncoder.matches(data.currentPassword(), currentUser.getPassword())) {
            throw new BusinessException("Current password is incorrect");
        }
        if (passwordEncoder.matches(data.newPassword(), currentUser.getPassword())) {
            throw new BusinessException("New password must be different from current password");
        }
        currentUser.setPassword(passwordEncoder.encode(data.newPassword()));
        userRepository.save(currentUser);
    }

    private void ensureEmailIsAvailableInUpdate(String email, UUID userId) {
        boolean exists = userRepository.findByEmailIgnoreCase(normalizeEmail(email)).filter(user -> !user.getId().equals(userId)).isPresent();
        if (exists) {
            throw new BusinessException("An account with this email already exists", HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS");
        }
    }

    public void deleteUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("User not found", HttpStatus.NOT_FOUND, "USER_NOT_FOUND"));
        userRepository.delete(user);
    }
}
