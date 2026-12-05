package com.example.clinic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration class SecurityConfig {
 @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
  return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a
   .requestMatchers("/mcp").hasRole("PATIENT")
   .requestMatchers("/staff/**").hasRole("STAFF")
   .anyRequest().denyAll()).httpBasic(Customizer.withDefaults()).build();
 }
 @Bean UserDetailsService users() {
  var encoder = new BCryptPasswordEncoder();
  return new InMemoryUserDetailsManager(
   User.withUsername("alice").password(encoder.encode("alice-demo")).roles("PATIENT").build(),
   User.withUsername("bob").password(encoder.encode("bob-demo")).roles("PATIENT").build(),
   User.withUsername("reviewer").password(encoder.encode("reviewer-demo")).roles("STAFF").build());
 }
}
