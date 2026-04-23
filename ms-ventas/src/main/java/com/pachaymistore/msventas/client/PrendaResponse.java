package com.pachaymistore.msventas.client;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO espejo de PrendaResponse de ms-inventario.
 * Solo contiene los campos que ms-ventas necesita para validar y enriquecer DetallePedido.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PrendaResponse {
    private Long idPrenda;
    private Long idLote;
    private Long idCategoria;
    private String codigoSku;
    private String talla;
    private String color;
    private String material;
    private BigDecimal precioVentaPublico;
    private Integer stock;
}
