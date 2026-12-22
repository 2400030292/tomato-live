package com.tomato.eval;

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
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/eval")
@ConditionalOnProperty(name = "app.eval.actors-enabled", havingValue = "true")
@RequiredArgsConstructor
public class EvalController {

    private final UserRepository userRepository;
    private final RiderRepository riderRepository;
    private final RestaurantRepository restaurantRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Data
    public static class ActorsRequest {
        private int riders;
        private int restaurants;
        private int customers;
        private Near near;
        private Integer rider_capacity = 2;

        @Data
        public static class Near {
            private double lat;
            private double lng;
        }
    }

    @PostMapping("/actors")
    @Transactional
    public ResponseEntity<Map<String, Object>> createActors(@RequestBody ActorsRequest req) {
        double baseLat = req.getNear() != null ? req.getNear().getLat() : 12.9716;
        double baseLng = req.getNear() != null ? req.getNear().getLng() : 77.5946;
        int capacity = req.getRider_capacity() != null ? req.getRider_capacity() : 2;
        String batch = UUID.randomUUID().toString().substring(0, 8);
        String encodedPass = passwordEncoder.encode("evalpass123");

        List<Map<String, Object>> ridersOut = new ArrayList<>();
        for (int i = 0; i < req.getRiders(); i++) {
            String email = "eval_rider_" + batch + "_" + i + "@tomato.test";
            User u = userRepository.save(User.builder().email(email).passwordHash(encodedPass).role(Role.RIDER).build());
            Rider r = riderRepository.save(Rider.builder().user(u).name("Rider " + i).capacity(capacity).build());
            String token = jwtService.generateToken(u.getId(), email, Role.RIDER, r.getId());
            ridersOut.add(Map.of("id", r.getId().toString(), "token", token, "capacity", r.getCapacity()));
        }

        List<Map<String, Object>> restaurantsOut = new ArrayList<>();
        for (int i = 0; i < req.getRestaurants(); i++) {
            String email = "eval_rest_" + batch + "_" + i + "@tomato.test";
            User u = userRepository.save(User.builder().email(email).passwordHash(encodedPass).role(Role.RESTAURANT).build());
            Restaurant rest = restaurantRepository.save(Restaurant.builder()
                    .user(u).name("Restaurant " + i).lat(baseLat).lng(baseLng).build());
            String token = jwtService.generateToken(u.getId(), email, Role.RESTAURANT, rest.getId());
            restaurantsOut.add(Map.of("id", rest.getId().toString(), "token", token));
        }

        List<Map<String, Object>> customersOut = new ArrayList<>();
        for (int i = 0; i < req.getCustomers(); i++) {
            String email = "eval_cust_" + batch + "_" + i + "@tomato.test";
            User u = userRepository.save(User.builder().email(email).passwordHash(encodedPass).role(Role.CUSTOMER).build());
            Customer c = customerRepository.save(Customer.builder()
                    .user(u).name("Customer " + i).lat(baseLat).lng(baseLng).build());
            String token = jwtService.generateToken(u.getId(), email, Role.CUSTOMER, c.getId());
            customersOut.add(Map.of("id", c.getId().toString(), "token", token));
        }

        return ResponseEntity.ok(Map.of(
                "riders", ridersOut,
                "restaurants", restaurantsOut,
                "customers", customersOut
        ));
    }
}
