package dev.jvmwire.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class AdminSecurity {
    @Bean
    InMemoryUserDetailsManager adminUsers(@Value("${jvmwire.admin.password:}") String password) {
        var users = new InMemoryUserDetailsManager();
        if (!password.isBlank()) {
            String encoded = new BCryptPasswordEncoder().encode(password);
            users.createUser(User.withUsername("admin").password("{bcrypt}" + encoded).roles("ADMIN").build());
        }
        return users;
    }

    @Bean
    SecurityFilterChain adminChain(HttpSecurity http) throws Exception {
        return http.securityMatcher("/admin", "/admin/**", "/sources/refresh", "/sources/suggest")
                .authorizeHttpRequests(auth -> auth.requestMatchers("/admin/login", "/sources/suggest").permitAll()
                        .anyRequest().hasRole("ADMIN"))
                .formLogin(login -> login.loginPage("/admin/login")
                        .defaultSuccessUrl("/admin/sources", true)
                        .failureUrl("/admin/login?error"))
                .logout(logout -> logout.logoutUrl("/admin/logout").logoutSuccessUrl("/sources"))
                .build();
    }
}
