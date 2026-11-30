package com.aurasync.aura.controller;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.aurasync.aura.dto.DispositivoResponse;
import com.aurasync.aura.repository.DispositivoRepository;

@RestController
@RequestMapping("/api/dispositivos")
public class DispositivoController {

    private final JdbcTemplate jdbc;
    private final DispositivoRepository
            dispositivoRepository;

    public DispositivoController(
            DispositivoRepository dispositivoRepository, JdbcTemplate jdbc
    ) {
        this.jdbc = jdbc;
        this.dispositivoRepository =
                dispositivoRepository;
    }

    public record Smartwatch(@NotBlank @Size(max = 120) String nombre,
                             @NotBlank @Size(max = 200) String identificadorBle) {}

    @PostMapping("/smartwatch")
    public DispositivoResponse registrar(@AuthenticationPrincipal Long cuenta,
                                          @Valid @RequestBody Smartwatch reloj) {
        Long id = jdbc.queryForObject("""
                insert into public.dispositivos
                    (usuario_id, tipo, nombre, estado, fecha_conexion,
                     pin_habilitado, intentos_fallidos, identificador_ble)
                values (?, 'Smartwatch', ?, 'Vinculado', current_timestamp, false, 0, ?)
                on conflict (usuario_id, identificador_ble) where identificador_ble is not null
                do update set fecha_conexion = excluded.fecha_conexion
                returning id
                """, Long.class, cuenta, reloj.nombre().strip(), reloj.identificadorBle().strip());
        return dispositivoRepository.findById(id).map(DispositivoResponse::fromEntity).orElseThrow();
    }

    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<List<DispositivoResponse>>
    obtenerPorUsuario(
            @PathVariable Long usuarioId, @AuthenticationPrincipal Long cuenta
    ) {
        if (!cuenta.equals(usuarioId)) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        }
        List<DispositivoResponse> respuesta =
                dispositivoRepository
                        .findByUsuarioIdOrderByFechaConexionDesc(
                                usuarioId
                        )
                        .stream()
                        .map(DispositivoResponse::fromEntity)
                        .toList();

        return ResponseEntity.ok(respuesta);
    }
}