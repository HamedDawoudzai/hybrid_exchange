package com.exchange.integration;

import com.exchange.dto.request.OrderRequest;
import com.exchange.entity.Order;
import com.exchange.enums.OrderType;
import com.exchange.repository.HoldingRepository;
import com.exchange.repository.OrderRepository;
import com.exchange.repository.UserRepository;
import com.exchange.service.OrderService;
import com.exchange.service.UserService;
import com.exchange.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the pessimistic locks on user cash and holdings prevent lost updates when many
 * market orders for the same account execute concurrently.
 */
class ConcurrentTradingIntegrationTest extends IntegrationTestBase {

    @Autowired private OrderService orderService;
    @Autowired private UserService userService;
    @Autowired private UserRepository userRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private HoldingRepository holdingRepository;

    @Test
    void concurrentBuysNeverOverspendOrLoseUpdates() throws Exception {
        String token = registerUser();
        long portfolioId = createPortfolio(token, "Concurrent");
        Long userId = perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/users/me"),
                token, null, 200).at("/data/id").asLong();
        BigDecimal deposit = new BigDecimal("10000");
        userService.depositCash(userId, deposit);

        BigDecimal price = stockPrice("TDLN");
        // Each order costs ~25% of the account, so only some can be fully funded.
        BigDecimal qty = deposit.multiply(new BigDecimal("0.25")).divide(price, 0, java.math.RoundingMode.DOWN);

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Callable<Boolean> task = () -> {
                start.await();
                try {
                    orderService.placeOrder(userId, new OrderRequest(portfolioId, "TDLN", OrderType.BUY, qty));
                    return true;
                } catch (Exception e) {
                    return false;
                }
            };
            results.add(pool.submit(task));
        }
        start.countDown();
        int succeeded = 0;
        for (Future<Boolean> f : results) {
            if (f.get()) succeeded++;
        }
        pool.shutdown();

        BigDecimal finalCash = userRepository.findById(userId).orElseThrow().getCashBalance();
        List<Order> buys = orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(o -> o.getType() == OrderType.BUY).toList();
        BigDecimal spent = buys.stream().map(Order::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal bought = buys.stream().map(Order::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal held = holdingRepository.findByPortfolioId(portfolioId).stream()
                .map(h -> h.getQuantity()).reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(succeeded).isGreaterThanOrEqualTo(4);
        assertThat(buys).hasSize(succeeded);
        assertThat(finalCash.signum()).isGreaterThanOrEqualTo(0);
        assertThat(spent.add(finalCash)).isEqualByComparingTo(deposit);   // no money created or lost
        assertThat(held).isEqualByComparingTo(bought);                    // no lost holding updates
    }
}
