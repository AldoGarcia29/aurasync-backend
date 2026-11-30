package com.aurasync.aura.controller;

import java.util.List;

import com.aurasync.aura.entity.Notificacion;
import com.aurasync.aura.repository.NotificacionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionController {
    private final NotificacionRepository repository;

    public NotificacionController(NotificacionRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<Notificacion> consultar(@AuthenticationPrincipal Long cuenta) {
        return repository.findByUsuarioIdAndEventoUuidIsNotNullOrderByFechaDesc(cuenta);
    }

    @PutMapping("/{id}/leida")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void marcarLeida(@AuthenticationPrincipal Long cuenta, @PathVariable Long id) {
        var aviso = repository.findByIdAndUsuarioId(id, cuenta)
                .filter(item -> item.getEventoUuid() != null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        aviso.setLeida(true);
    }
}
