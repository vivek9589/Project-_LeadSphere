package com.braininventory.leadsphere.user_service.config;

import com.braininventory.leadsphere.user_service.entity.User;
import com.braininventory.leadsphere.user_service.enums.Role;
import com.braininventory.leadsphere.user_service.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Seeds one local ADMIN account so the frontend can log in against a fresh database.
 * Active only for the dev/default profile; never runs in staging or prod.
 */
@Slf4j
@Configuration
@Profile({"dev", "default"})
public class DevAdminSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final String email;
    private final String password;
    private final String firstName;
    private final String lastName;

    public DevAdminSeeder(
            UserRepository userRepository,
            @Value("${leadsphere.dev.admin.email:admin@example.com}") String email,
            @Value("${leadsphere.dev.admin.password:admin123}") String password,
            @Value("${leadsphere.dev.admin.first-name:System}") String firstName,
            @Value("${leadsphere.dev.admin.last-name:Admin}") String lastName) {
        this.userRepository = userRepository;
        this.email = email;
        this.password = password;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmail(email)) {
            return;
        }

        User admin = new User();
        admin.setFirstName(firstName);
        admin.setLastName(lastName);
        admin.setEmail(email);
        // Auth service uses DelegatingPasswordEncoder; createSalesUser/updatePassword store "{noop}" values.
        admin.setPassword("{noop}" + password);
        admin.setRole(Role.ADMIN);
        admin.setIsActive(true);

        userRepository.save(admin);
        log.warn("Dev seed: created ADMIN user '{}' with password '{}' (local development only)", email, password);
    }
}
