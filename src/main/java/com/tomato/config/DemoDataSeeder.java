package com.tomato.config;

import com.tomato.customer.Customer;
import com.tomato.customer.CustomerRepository;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import com.tomato.rider.Rider;
import com.tomato.rider.RiderRepository;
import com.tomato.user.Role;
import com.tomato.user.User;
import com.tomato.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DemoDataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final RestaurantRepository restaurantRepository;
    private final RiderRepository riderRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (userRepository.existsByEmail("customer")) {
            return;
        }
        String pass = passwordEncoder.encode("demo1234");

        User custUser = userRepository.save(User.builder().email("demo.customer@tomato.test").passwordHash(pass).role(Role.CUSTOMER).build());
        customerRepository.save(Customer.builder().user(custUser).name("Demo Customer").lat(12.9800).lng(77.6000).build());

        User restUser = userRepository.save(User.builder().email("demo.restaurant@tomato.test").passwordHash(pass).role(Role.RESTAURANT).build());
        restaurantRepository.save(Restaurant.builder().user(restUser).name("Spice Garden").lat(12.9716).lng(77.5946).build());

        User riderUser = userRepository.save(User.builder().email("demo.rider@tomato.test").passwordHash(pass).role(Role.RIDER).build());
        riderRepository.save(Rider.builder().user(riderUser).name("Arjun (Demo Rider)").capacity(2).build());

        String simplePass = passwordEncoder.encode("1234");
        User c2 = userRepository.save(User.builder().email("customer").passwordHash(simplePass).role(Role.CUSTOMER).build());
        customerRepository.save(Customer.builder().user(c2).name("Maya Lin").lat(12.9800).lng(77.6000).build());
        User r2 = userRepository.save(User.builder().email("restaurant").passwordHash(simplePass).role(Role.RESTAURANT).build());
        restaurantRepository.save(Restaurant.builder().user(r2).name("Osteria Pomodoro").lat(12.9716).lng(77.5946).build());
        User d2 = userRepository.save(User.builder().email("rider").passwordHash(simplePass).role(Role.RIDER).build());
        riderRepository.save(Rider.builder().user(d2).name("Marco Rossi").capacity(2).build());

        log.info("Seeded demo customer, restaurant (Spice Garden), and rider (Arjun)");
    }
}
