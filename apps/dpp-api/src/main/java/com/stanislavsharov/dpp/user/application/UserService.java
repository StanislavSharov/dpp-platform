package com.stanislavsharov.dpp.user.application;

import com.stanislavsharov.dpp.user.domain.User;
import com.stanislavsharov.dpp.user.domain.UserNotFoundException;
import com.stanislavsharov.dpp.user.persistence.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import static com.stanislavsharov.dpp.common.validation.Identifiers.requireId;

@Service
public class UserService {

    private final  UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@userAuth.canReadUser(#userId, authentication)")
    public User findById (UUID id) {
        requireId(id, "id");
        Optional <User> user = userRepository.findById(id);

        if(user.isEmpty()){
            throw new UserNotFoundException(id);
        }
        return user.get();
    }

    @Transactional(readOnly = true)
    public User findByEmail(String email) {

        String normalizedEmail = email.strip().toLowerCase(Locale.ROOT);

        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UserNotFoundException(normalizedEmail));
    }




}
