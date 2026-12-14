package com.bassim.assistantvendeuria.repositories;

import com.bassim.assistantvendeuria.entities.Customer;
import com.bassim.assistantvendeuria.entities.Order;
import com.bassim.assistantvendeuria.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByCustomer(Customer customer);
    List<Order> findByStatus(OrderStatus status);
    Optional<Order> findByOrderNumber(String orderNumber);
}