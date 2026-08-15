package com.example.jwtauthlab.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.jwtauthlab.user.Role;
import com.example.jwtauthlab.user.UserAccount;
import com.example.jwtauthlab.user.UserRepository;

@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seedUsers(UserRepository users, PasswordEncoder encoder) {
        return args -> {
            if (users.count() == 0) {
                users.save(new UserAccount("alice", encoder.encode("password123"), Role.USER));
                users.save(new UserAccount("admin", encoder.encode("admin123"), Role.ADMIN));
            }
        };
    }
}
