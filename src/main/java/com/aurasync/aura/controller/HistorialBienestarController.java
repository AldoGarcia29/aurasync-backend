package com.aurasync.aura.controller;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/historial-bienestar")
public class HistorialBienestarController {
    private static final String BORRADO = "__borrado__";
    private final JdbcTemplate jdbc;

    public HistorialBienestarController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Evento(@NotNull UUID eventoUuid, @NotBlank @Size(max = 100) String type,
                         @NotBlank @Size(max = 300) String action,
                         @NotNull @PastOrPresent OffsetDateTime date) {}

    @GetMapping
    public List<Evento> consultar(@AuthenticationPrincipal Long cuenta) {
        return jdbc.query("""
                select evento_uuid, tipo, accion, fecha_evento
                from public.historial_bienestar where usuario_id = ? and tipo <> ?
                order by fecha_evento desc, id desc
                """, (rs, row) -> new Evento(rs.getObject("evento_uuid", UUID.class),
                rs.getString("tipo"), rs.getString("accion"),
                rs.getObject("fecha_evento", OffsetDateTime.class)), cuenta, BORRADO);
    }

    @PostMapping
    @Transactional
    public Map<String, Boolean> guardar(@AuthenticationPrincipal Long cuenta,
                                        @Valid @RequestBody Evento evento) {
        if (BORRADO.equals(evento.type())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        bloquearCuenta(cuenta);
        var cortes = jdbc.query("""
                select fecha_evento from public.historial_bienestar
                where usuario_id = ? and tipo = ?
                """, (rs, row) -> rs.getObject(1, OffsetDateTime.class), cuenta, BORRADO);
        if (cortes.stream().anyMatch(corte -> !evento.date().isAfter(corte))) {
            return Map.of("descartadoPorBorrado", true);
        }
        jdbc.update("""
                insert into public.historial_bienestar
                    (usuario_id, evento_uuid, tipo, accion, titulo, fecha_evento)
                values (?, ?, ?, ?, ?, ?)
                on conflict (usuario_id, evento_uuid) do nothing
                """, cuenta, evento.eventoUuid(), evento.type(), evento.action(), evento.type(), evento.date());
        return Map.of("descartadoPorBorrado", false);
    }

    @DeleteMapping
    @Transactional
    public Map<String, OffsetDateTime> borrar(@AuthenticationPrincipal Long cuenta) {
        bloquearCuenta(cuenta);
        var corte = jdbc.query("select clock_timestamp()",
                (rs, row) -> rs.getObject(1, OffsetDateTime.class)).getFirst();
        jdbc.update("delete from public.historial_bienestar where usuario_id = ?", cuenta);
        jdbc.update("""
                insert into public.historial_bienestar
                    (usuario_id, evento_uuid, tipo, accion, titulo, fecha_evento)
                values (?, ?, ?, 'borrar', '', ?)
                """, cuenta, UUID.randomUUID(), BORRADO, corte);
        return Map.of("borradoHasta", corte);
    }

    private void bloquearCuenta(Long cuenta) {
        jdbc.queryForObject("select id from public.usuarios where id = ? for update", Long.class, cuenta);
    }
}
