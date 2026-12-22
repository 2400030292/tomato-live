package com.tomato.auth;

import com.tomato.common.ApiException;
import com.tomato.customer.Customer;
import com.tomato.customer.CustomerRepository;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import com.tomato.rider.Rider;
import com.tomato.rider.RiderRepository;
import com.tomato.security.JwtService;
import com.tomato.user.Role;
import com.tomato.user.User;
import com.tomato.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final RestaurantRepository restaurantRepository;
    private final RiderRepository riderRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest req) {
        if (userRepository.existsByEmail(req.getEmail())) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        }

        User user = userRepository.save(User.builder()
                .email(req.getEmail())
                .passwordHash(passwordEncoder.encode(req.getPassword()))
                .role(req.getRole())
                .build());

        UUID actorId = createActorProfile(user, req);
        String token = jwtService.generateToken(user.getId(), user.getEmail(), user.getRole(), actorId);
        return new AuthDtos.AuthResponse(token, user.getId(), actorId, user.getRole());
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest req) {
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        UUID actorId = resolveActorId(user);
        String token = jwtService.generateToken(user.getId(), user.getEmail(), user.getRole(), actorId);
        return new AuthDtos.AuthResponse(token, user.getId(), actorId, user.getRole());
    }

    private UUID createActorProfile(User user, AuthDtos.RegisterRequest req) {
        return switch (user.getRole()) {
            case CUSTOMER -> customerRepository.save(Customer.builder()
                    .user(user)
                    .name(req.getName())
                    .lat(req.getLat() != null ? req.getLat() : 12.9716)
                    .lng(req.getLng() != null ? req.getLng() : 77.5946)
                    .build()).getId();
            case RESTAURANT -> restaurantRepository.save(Restaurant.builder()
                    .user(user)
                    .name(req.getName())
                    .lat(req.getLat() != null ? req.getLat() : 12.9716)
                    .lng(req.getLng() != null ? req.getLng() : 77.5946)
                    .build()).getId();
            case RIDER -> riderRepository.save(Rider.builder()
                    .user(user)
                    .name(req.getName())
                    .capacity(req.getCapacity() != null ? req.getCapacity() : 2)
                    .build()).getId();
            case ADMIN -> null;
        };
    }

    private UUID resolveActorId(User user) {
        return switch (user.getRole()) {
            case CUSTOMER -> customerRepository.findByUserId(user.getId()).map(Customer::getId).orElse(null);
            case RESTAURANT -> restaurantRepository.findByUserId(user.getId()).map(Restaurant::getId).orElse(null);
            case RIDER -> riderRepository.findByUserId(user.getId()).map(Rider::getId).orElse(null);
            case ADMIN -> null;
        };
    }
}
