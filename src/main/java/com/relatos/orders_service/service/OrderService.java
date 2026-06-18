package com.relatos.orders_service.service;

import com.relatos.orders_service.dto.BookResponse;
import com.relatos.orders_service.dto.OrderCreatedEvent;
import com.relatos.orders_service.dto.OrderItemEvent;
import com.relatos.orders_service.dto.OrderItemResponse;
import com.relatos.orders_service.dto.OrderRequest;
import com.relatos.orders_service.dto.OrderResponse;
import com.relatos.orders_service.dto.UserResponse;
import com.relatos.orders_service.exception.OrderBusinessException;
import com.relatos.orders_service.model.Order;
import com.relatos.orders_service.model.OrderItem;
import com.relatos.orders_service.model.OrderStatus;
import com.relatos.orders_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private static final String CATALOGUE_BOOK_URI = "http://catalogue-service/api/v1/books/{id}";
    private static final String USER_URI = "http://users-service/api/v1/users/{id}";

    private final OrderRepository orderRepository;
    private final WebClient.Builder loadBalancedWebClientBuilder;
    private final OrderEventPublisher orderEventPublisher;

    public OrderResponse createOrder(OrderRequest request) {
        Order order = Order.builder()
                .userId(request.getUserId())
                .orderDate(LocalDateTime.now())
                .status(OrderStatus.PENDING)
                .total(BigDecimal.ZERO)
                .items(new ArrayList<>())
                .build();

        BigDecimal totalOrden = BigDecimal.ZERO;

        for (var itemReq : request.getItems()) {
            BookResponse book = fetchBook(itemReq.getBookId());

            if (!book.isVisible()) {
                throw new OrderBusinessException(
                        "Libro no disponible (oculto): ID " + itemReq.getBookId());
            }

            if (book.getStock() == null || book.getStock() < itemReq.getQuantity()) {
                throw new OrderBusinessException(
                        "Stock insuficiente para el libro '" + book.getTitulo()
                                + "'. Disponible: " + (book.getStock() != null ? book.getStock() : 0)
                                + ", solicitado: " + itemReq.getQuantity());
            }

            OrderItem item = OrderItem.builder()
                    .order(order)
                    .bookId(itemReq.getBookId())
                    .quantity(itemReq.getQuantity())
                    .price(book.getPrecioCop())
                    .build();

            order.getItems().add(item);
            totalOrden = totalOrden.add(book.getPrecioCop().multiply(BigDecimal.valueOf(itemReq.getQuantity())));
        }

        order.setTotal(totalOrden);

        Order savedOrder = orderRepository.save(order);

        publishOrderCreatedEvent(savedOrder);

        return convertToResponse(savedOrder);
    }

    private void publishOrderCreatedEvent(Order order) {
        UserResponse user = fetchUser(order.getUserId());

        List<OrderItemEvent> itemEvents = order.getItems().stream()
                .map(item -> OrderItemEvent.builder()
                        .bookId(item.getBookId())
                        .bookTitle(resolveBookTitle(item.getBookId()))
                        .quantity(item.getQuantity())
                        .price(item.getPrice())
                        .build())
                .toList();

        OrderCreatedEvent event = OrderCreatedEvent.builder()
                .orderId(order.getId())
                .userId(order.getUserId())
                .userEmail(user != null ? user.getEmail() : null)
                .userName(user != null ? user.getNombre() : null)
                .total(order.getTotal())
                .orderDate(order.getOrderDate().toString())
                .items(itemEvents)
                .build();

        orderEventPublisher.publishOrderCreated(event);
    }

    private UserResponse fetchUser(Long userId) {
        try {
            return loadBalancedWebClientBuilder.build()
                    .get()
                    .uri(USER_URI, userId)
                    .retrieve()
                    .bodyToMono(UserResponse.class)
                    .block();
        } catch (Exception e) {
            log.warn("No se pudo obtener el usuario {} para el evento: {}", userId, e.getMessage());
            return null;
        }
    }

    private String resolveBookTitle(Long bookId) {
        try {
            BookResponse book = fetchBook(bookId);
            return book.getTitulo();
        } catch (OrderBusinessException e) {
            return "Libro ID " + bookId;
        }
    }

    public List<OrderResponse> getOrdersByUser(Long userId) {
        List<Order> orders = orderRepository.findByUserIdOrderByOrderDateDesc(userId);
        return orders.stream().map(this::convertToResponse).toList();
    }

    private BookResponse fetchBook(Long bookId) {
        try {
            BookResponse book = loadBalancedWebClientBuilder.build()
                    .get()
                    .uri(CATALOGUE_BOOK_URI, bookId)
                    .retrieve()
                    .bodyToMono(BookResponse.class)
                    .block();

            if (book == null) {
                throw new OrderBusinessException("Libro no encontrado: ID " + bookId, HttpStatus.NOT_FOUND);
            }
            return book;
        } catch (WebClientResponseException.NotFound e) {
            throw new OrderBusinessException("Libro no encontrado: ID " + bookId, HttpStatus.NOT_FOUND);
        } catch (WebClientResponseException e) {
            throw new OrderBusinessException(
                    "Error al consultar el catálogo: " + e.getMessage(),
                    HttpStatus.BAD_GATEWAY);
        }
    }

    private OrderResponse convertToResponse(Order order) {
        List<OrderItemResponse> itemsResponse = order.getItems().stream()
                .map(item -> {
                    try {
                        BookResponse book = fetchBook(item.getBookId());
                        return OrderItemResponse.builder()
                                .bookId(item.getBookId())
                                .bookTitle(book.getTitulo())
                                .quantity(item.getQuantity())
                                .price(item.getPrice())
                                .build();
                    } catch (OrderBusinessException e) {
                        return OrderItemResponse.builder()
                                .bookId(item.getBookId())
                                .bookTitle("Libro ID " + item.getBookId())
                                .quantity(item.getQuantity())
                                .price(item.getPrice())
                                .build();
                    }
                })
                .toList();

        return OrderResponse.builder()
                .id(order.getId())
                .userId(order.getUserId())
                .orderDate(order.getOrderDate())
                .total(order.getTotal())
                .status(order.getStatus().name())
                .items(itemsResponse)
                .build();
    }
}
