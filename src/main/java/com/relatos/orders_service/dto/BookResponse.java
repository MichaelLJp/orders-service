package com.relatos.orders_service.dto;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookResponse {

    private Long id;
    private String titulo;
    private String autor;
    private String genero;
    private String isbn;
    private BigDecimal precioCop;
    private Double valoracion;
    private boolean visible;
    private Integer stock;
}