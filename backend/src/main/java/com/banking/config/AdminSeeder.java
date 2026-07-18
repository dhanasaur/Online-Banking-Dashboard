package com.banking.config;

import com.banking.model.User;
import com.banking.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Bootstrap component to ensure at least one SYSTEM_ADMIN exists.
 * Runs on application startup.
 */
@Component
public class AdminSeeder implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(AdminSeeder.class);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        if (!userRepository.existsByRole("SYSTEM_ADMIN")) {
            logger.info("No SYSTEM_ADMIN found. Creating default admin user.");
            User admin = new User();
            admin.setUsername("Admin");
            admin.setPassword(passwordEncoder.encode("Admin@123"));
            admin.setRole("SYSTEM_ADMIN");
            
            userRepository.save(admin);
            logger.info("Default SYSTEM_ADMIN created with username 'Admin'. Please change the password in production.");
        } else {
            logger.info("SYSTEM_ADMIN user already exists. Skipping bootstrap.");
        }
    }
}
