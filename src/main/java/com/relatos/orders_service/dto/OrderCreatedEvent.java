package com.relatos.orders_service.dto;

import lombok.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * Evento publicado cuando un pedido se crea correctamente. Lo consume
 * comms-service para notificar por correo al cliente. Debe mantener la misma
 * estructura que el DTO homonimo del consumidor.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderCreatedEvent implements Serializable {

    private Long orderId;

    private Long userId;

    private String userEmail;

    private String userName;

    private BigDecimal total;

    private String orderDate;

    private List<OrderItemEvent> items;
}
