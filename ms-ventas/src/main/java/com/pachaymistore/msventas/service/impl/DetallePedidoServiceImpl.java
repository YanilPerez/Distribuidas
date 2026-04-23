package com.pachaymistore.msventas.service.impl;

import com.pachaymistore.msventas.client.InventarioClient;
import com.pachaymistore.msventas.client.PrendaResponse;
import com.pachaymistore.msventas.dto.DetallePedidoRequest;
import com.pachaymistore.msventas.dto.DetallePedidoResponse;
import com.pachaymistore.msventas.entity.DetallePedidoEntity;
import com.pachaymistore.msventas.mapper.DetallePedidoMapper;
import com.pachaymistore.msventas.repository.DetallePedidoRepository;
import com.pachaymistore.msventas.service.DetallePedidoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@Transactional
public class DetallePedidoServiceImpl implements DetallePedidoService {

    private final DetallePedidoRepository detallePedidoRepository;
    private final InventarioClient inventarioClient;

    public DetallePedidoServiceImpl(
            DetallePedidoRepository detallePedidoRepository,
            InventarioClient inventarioClient) {
        this.detallePedidoRepository = detallePedidoRepository;
        this.inventarioClient = inventarioClient;
    }

    @Override
    public DetallePedidoResponse crear(DetallePedidoRequest request) {
        // Validación via Feign: verificar que la prenda existe en ms-inventario
        // y autocompletar precioUnitario si el cliente no lo envió.
        // Si ms-inventario no está disponible, se registra una advertencia y se continúa
        // con el valor que vino en el request (degradación elegante).
        if (request.getPrecioUnitario() == null) {
            try {
                PrendaResponse prenda = inventarioClient.obtenerPrenda(request.getIdPrenda());
                request.setPrecioUnitario(prenda.getPrecioVentaPublico());
                log.info("Precio autocompletado desde ms-inventario: {} para prenda ID {}",
                        prenda.getPrecioVentaPublico(), request.getIdPrenda());
            } catch (Exception e) {
                log.warn("No se pudo consultar ms-inventario para prenda ID {}. " +
                        "Se requiere precioUnitario en el request. Causa: {}",
                        request.getIdPrenda(), e.getMessage());
                throw new IllegalStateException(
                        "ms-inventario no disponible y precioUnitario no fue enviado. " +
                        "Envía el precio manualmente o asegúrate de que ms-inventario esté activo.");
            }
        } else {
            // Validar que la prenda existe (soft validation: solo log si inventario está caído)
            try {
                inventarioClient.obtenerPrenda(request.getIdPrenda());
                log.debug("Prenda ID {} validada en ms-inventario.", request.getIdPrenda());
            } catch (Exception e) {
                log.warn("No se pudo validar la prenda ID {} en ms-inventario. " +
                        "Se acepta el detalle con el precio enviado. Causa: {}",
                        request.getIdPrenda(), e.getMessage());
            }
        }

        DetallePedidoEntity entity = DetallePedidoMapper.toEntity(request);
        DetallePedidoEntity guardado = detallePedidoRepository.save(entity);
        return DetallePedidoMapper.toResponse(guardado);
    }

    @Override
    @Transactional(readOnly = true)
    public DetallePedidoResponse obtenerPorId(Long idDetalle) {
        DetallePedidoEntity entity = detallePedidoRepository.findById(idDetalle)
                .orElseThrow(() -> new IllegalArgumentException("Detalle no encontrado: " + idDetalle));
        return DetallePedidoMapper.toResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DetallePedidoResponse> listar() {
        return detallePedidoRepository.findAll().stream()
                .map(DetallePedidoMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DetallePedidoResponse> listarPorPedido(Long idPedido) {
        return detallePedidoRepository.findByPedido_IdPedido(idPedido).stream()
                .map(DetallePedidoMapper::toResponse)
                .toList();
    }

    @Override
    public DetallePedidoResponse actualizar(Long idDetalle, DetallePedidoRequest request) {
        DetallePedidoEntity entity = detallePedidoRepository.findById(idDetalle)
                .orElseThrow(() -> new IllegalArgumentException("Detalle no encontrado: " + idDetalle));
        DetallePedidoMapper.copyToEntity(request, entity);
        DetallePedidoEntity actualizado = detallePedidoRepository.save(entity);
        return DetallePedidoMapper.toResponse(actualizado);
    }

    @Override
    public void eliminar(Long idDetalle) {
        if (!detallePedidoRepository.existsById(idDetalle)) {
            throw new IllegalArgumentException("Detalle no encontrado: " + idDetalle);
        }
        detallePedidoRepository.deleteById(idDetalle);
    }
}
