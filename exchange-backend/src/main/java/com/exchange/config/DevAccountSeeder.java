package com.exchange.config;

import com.exchange.entity.Portfolio;
import com.exchange.entity.User;
import com.exchange.repository.PortfolioRepository;
import com.exchange.repository.UserRepository;
import com.exchange.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Creates fictional development accounts so the simulator can be explored without registering.
 *
 * <p>The accounts, e-mail addresses (reserved {@code example.com} domain) and passwords are
 * development-only fixtures. Balances are virtual currency. Seeding is idempotent: an account is
 * only created if its username does not exist yet. Disable with
 * {@code app.seed.demo-accounts=false}.</p>
 */
@Slf4j
@Component
@Order(20)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed.demo-accounts", havingValue = "true", matchIfMissing = true)
public class DevAccountSeeder implements CommandLineRunner {

    /** Development-only credentials. Never reuse these anywhere else. */
    public record DemoAccount(String username, String email, String password, String firstName, String lastName,
                              String portfolioName, BigDecimal virtualCash) {
    }

    public static final List<DemoAccount> DEMO_ACCOUNTS = List.of(
            new DemoAccount("demo_trader", "demo.trader@example.com", "demo-pass-123",
                    "Demo", "Trader", "Simulation Portfolio", new BigDecimal("100000.00")),
            new DemoAccount("sim_analyst", "sim.analyst@example.com", "sim-pass-123",
                    "Sim", "Analyst", "Strategy Sandbox", new BigDecimal("25000.00"))
    );

    private final UserRepository userRepository;
    private final PortfolioRepository portfolioRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserService userService;

    @Override
    public void run(String... args) {
        for (DemoAccount account : DEMO_ACCOUNTS) {
            if (Boolean.TRUE.equals(userRepository.existsByUsername(account.username()))) {
                continue;
            }
            User user = userRepository.save(User.builder()
                    .username(account.username())
                    .email(account.email())
                    .password(passwordEncoder.encode(account.password()))
                    .firstName(account.firstName())
                    .lastName(account.lastName())
                    .enabled(true)
                    .build());

            portfolioRepository.save(Portfolio.builder()
                    .user(user)
                    .name(account.portfolioName())
                    .description("Fictional development portfolio (virtual currency)")
                    .build());

            // Goes through the regular deposit path so a DEPOSIT transaction is recorded.
            userService.depositCash(user.getId(), account.virtualCash());
            log.info("Seeded development account '{}' with {} virtual cash", account.username(), account.virtualCash());
        }
    }
}
