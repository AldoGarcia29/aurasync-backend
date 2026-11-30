package com.aurasync.aura.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.stereotype.Service;

import com.aurasync.aura.entity.Biometria;
import com.aurasync.aura.entity.Notificacion;
import com.aurasync.aura.repository.NotificacionRepository;
import java.util.List;

import com.aurasync.aura.dto.NotificacionPreviewDTO;

@Service
public class NotificacionService {

    private final NotificacionRepository repository;

    public NotificacionService(
            NotificacionRepository repository
    ) {
        this.repository = repository;
    }

    public Notificacion crearDesdeBiometria(
            Biometria biometria
    ) {
        Notificacion notificacion =
                new Notificacion();

        notificacion.setUsuarioId(
                biometria.getUsuarioId()
        );

        notificacion.setBiometriaId(
                biometria.getId()
        );

        notificacion.setEventoUuid(biometria.getLecturaUuid());
        notificacion.setLeida(false);
        notificacion.setFecha(biometria.getFechaCaptura() == null
                ? LocalDateTime.now(ZoneOffset.UTC)
                : biometria.getFechaCaptura().withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime());

        boolean pruebaEsp32 = "esp32_simulado".equals(biometria.getOrigen());
        if (biometria.getRitmoCardiaco() != null && biometria.getRitmoCardiaco() > 100) {
            notificacion.setTitulo(pruebaEsp32
                    ? "Prueba ESP32: ritmo cardiaco elevado" : "Ritmo cardiaco elevado");
            notificacion.setPrioridad("ALTA");
            notificacion.setMensaje(
                    "Se detectó un ritmo cardiaco de "
                    + biometria.getRitmoCardiaco()
                    + " lpm. Realiza una pausa y practica "
                    + "respiración lenta."
            );
        } else if (
                !pruebaEsp32 && biometria.getHorasSueno() != null && biometria.getHorasSueno().doubleValue() < 6
        ) {
            notificacion.setTitulo(
                    "Descanso insuficiente"
            );
            notificacion.setPrioridad("ALTA");
            notificacion.setMensaje(
                    "Registraste "
                    + biometria.getHorasSueno()
                    + " horas de sueño. Procura descansar "
                    + "y reducir actividades intensas."
            );
        } else if (!pruebaEsp32 && biometria.getPasos() != null && biometria.getPasos() < 3000) {
            notificacion.setTitulo(
                    "Actividad baja"
            );
            notificacion.setPrioridad("MEDIA");
            notificacion.setMensaje(
                    "Registraste "
                    + biometria.getPasos()
                    + " pasos. Una caminata corta puede "
                    + "ayudarte a mejorar tu energía."
            );
        }

        return notificacion.getTitulo() == null ? null : repository.save(notificacion);
    }

    public List<NotificacionPreviewDTO> obtenerPendientes(
        Long usuarioId
) {
    return repository
            .pendientesDelReloj(usuarioId)
            .stream()
            .map(
                    notificacion ->
                            new NotificacionPreviewDTO(
                                    notificacion.getId(),
                                    notificacion.getPrioridad(),
                                    notificacion.getFecha()
                            )
            )
            .toList();
}
}