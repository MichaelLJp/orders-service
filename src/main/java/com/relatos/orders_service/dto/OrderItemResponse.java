package com.relatos.orders_service.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemResponse {

    private Long bookId;
    private String bookTitle;
    private Integer quantity;
    private BigDecimal price;
}