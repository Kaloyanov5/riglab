package github.kaloyanov5.riglab.service;

import java.nio.charset.StandardCharsets;
import github.kaloyanov5.riglab.dto.MessageCode;
import github.kaloyanov5.riglab.exception.ApiException;
import org.springframework.http.HttpStatus;
import github.kaloyanov5.riglab.dto.RegisterRequest;
import github.kaloyanov5.riglab.entity.Role;
import github.kaloyanov5.riglab.entity.User;
import github.kaloyanov5.riglab.exception.ResourceNotFoundException;
import github.kaloyanov5.riglab.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, MessageCode.USERNAME_TAKEN);
        }
        // BCrypt reads at most 72 bytes, and one Cyrillic letter takes two
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, MessageCode.PASSWORD_TOO_LONG);
        }
        User user = new User();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public User getByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException(MessageCode.NOT_FOUND));
    }
}
