package com.pachaymistore.msventas.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Cliente Feign que permite a ms-ventas consultar datos de prendas en ms-inventario.
 *
 * <p>Cuando Eureka está activo, Feign resuelve automáticamente "MS-INVENTARIO"
 * usando el Load Balancer. Si Eureka no está disponible, puede configurarse
 * la URL directa con la propiedad {@code inventario.service.url}.
 *
 * <p>Uso principal: validar que una prenda existe antes de crear un DetallePedido,
 * y obtener el precio de venta al público para autocompletar el precioUnitario.
 */
@FeignClient(
        name = "MS-INVENTARIO",
        url = "${inventario.service.url:}",   // vacío → usa Eureka; si se define → URL fija
        path = "/api/v1/prendas"
)
public interface InventarioClient {

    /**
     * Obtiene los datos completos de una prenda por su ID.
     *
     * @param id identificador de la prenda en ms-inventario
     * @return datos de la prenda, incluyendo stock y precio de venta al público
     */
    @GetMapping("/{id}")
    PrendaResponse obtenerPrenda(@PathVariable("id") Long id);
}
