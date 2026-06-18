package com.relatos.orders_service.service;

import com.relatos.orders_service.dto.OrderCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.order-created-routing-key}")
    private String orderCreatedRoutingKey;

    public void publishOrderCreated(OrderCreatedEvent event) {
        try {
            rabbitTemplate.convertAndSend(exchange, orderCreatedRoutingKey, event);
            log.info("Evento 'pedido creado' publicado para el pedido {}", event.getOrderId());
        } catch (Exception e) {
            log.error("No se pudo publicar el evento del pedido {}: {}",
                    event.getOrderId(), e.getMessage());
        }
    }
}
