package com.aurasync.aura.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;

import com.aurasync.aura.entity.Biometria;
import com.aurasync.aura.repository.BiometriaRepository;

@Service
public class BiometriaService {

    private final JdbcTemplate jdbc;
    private final BiometriaRepository repository;
    private final NotificacionService notificacionService;

    public BiometriaService(
            BiometriaRepository repository,
            NotificacionService notificacionService, JdbcTemplate jdbc
    ) {
        this.jdbc = jdbc;
        this.repository = repository;
        this.notificacionService = notificacionService;
    }

    @org.springframework.transaction.annotation.Transactional
    public Biometria guardarPrueba(Long usuarioId, LecturaEsp32 prueba) {
        var dispositivos = jdbc.queryForList("""
                select id from public.dispositivos
                where identificador_ble = ? and usuario_id = ? and tipo = 'Smartwatch'
                """, Long.class, prueba.identificadorBle(), usuarioId);
        if (dispositivos.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND, "Dispositivo BLE no registrado");
        }
        var lectura = new Lectura(dispositivos.getFirst(), prueba.lecturaUuid(),
                prueba.fechaCaptura(), prueba.ritmoCardiaco(), prueba.pasos(), prueba.actividadMinutos(), prueba.horasSueno());
        return guardar(usuarioId, lectura, "esp32_simulado", prueba.inicioAlerta());
    }

    public record LecturaEsp32(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 200)
            String identificadorBle,
            @jakarta.validation.constraints.NotNull java.util.UUID lecturaUuid,
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.PastOrPresent
            java.time.OffsetDateTime fechaCaptura,
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Min(1)
            @jakarta.validation.constraints.Max(300) Integer ritmoCardiaco,
            @jakarta.validation.constraints.PositiveOrZero Integer pasos,
            @jakarta.validation.constraints.PositiveOrZero Integer actividadMinutos,
            @jakarta.validation.constraints.DecimalMin("0") @jakarta.validation.constraints.DecimalMax("24")
            BigDecimal horasSueno,
            boolean inicioAlerta
    ) {}

    @org.springframework.transaction.annotation.Transactional
    public Biometria guardar(Long usuarioId, Lectura lectura) {
        return guardar(usuarioId, lectura, "smartwatch", true);
    }

    private Biometria guardar(Long usuarioId, Lectura lectura, String origen, boolean evaluarAviso) {
        jdbc.queryForObject("select id from public.usuarios where id = ? for update", Long.class, usuarioId);
        var dispositivos = jdbc.queryForList("""
                select id from public.dispositivos
                where id = ? and usuario_id = ? and tipo = 'Smartwatch'
                """, Long.class, lectura.dispositivoId(), usuarioId);
        if (dispositivos.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND);
        }

        var existente = repository.findByUsuarioIdAndLecturaUuid(usuarioId, lectura.lecturaUuid());
        if (existente.isPresent()) {
            var confirmada = existente.get();
            if (!lectura.dispositivoId().equals(confirmada.getDispositivoId())
                    || !origen.equals(confirmada.getOrigen())) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.CONFLICT);
            }
            return confirmada;
        }

        var biometria = new Biometria();
        biometria.setUsuarioId(usuarioId);
        biometria.identificar(lectura.dispositivoId(), origen, lectura.lecturaUuid(), lectura.fechaCaptura());
        biometria.setFecha(lectura.fechaCaptura().withOffsetSameInstant(java.time.ZoneOffset.UTC).toLocalDateTime());
        biometria.setRitmoCardiaco(lectura.ritmoCardiaco());
        biometria.setPasos(lectura.pasos());
        biometria.setActividadMinutos(lectura.actividadMinutos());
        biometria.setHorasSueno(lectura.horasSueno());
        var guardada = repository.save(biometria);
        if (evaluarAviso) notificacionService.crearDesdeBiometria(guardada);
        return guardada;
    }

    public record Lectura(
            @jakarta.validation.constraints.NotNull Long dispositivoId,
            @jakarta.validation.constraints.NotNull java.util.UUID lecturaUuid,
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.PastOrPresent
            java.time.OffsetDateTime fechaCaptura,
            @jakarta.validation.constraints.Positive Integer ritmoCardiaco,
            @jakarta.validation.constraints.PositiveOrZero Integer pasos,
            @jakarta.validation.constraints.PositiveOrZero Integer actividadMinutos,
            @jakarta.validation.constraints.DecimalMin("0") @jakarta.validation.constraints.DecimalMax("24")
            BigDecimal horasSueno
    ) {
        @jakarta.validation.constraints.AssertTrue
        public boolean isMedida() {
            return ritmoCardiaco != null || pasos != null || actividadMinutos != null || horasSueno != null;
        }
    }

    public java.util.Optional<Biometria> obtenerUltimaLectura(Long usuarioId) {
        return repository.findTopByUsuarioIdAndOrigenOrderByFechaCapturaDescIdDesc(usuarioId, "smartwatch");
    }

    public List<Biometria> obtenerHistorial(Long usuarioId) {
        return repository.findByUsuarioIdAndOrigenOrderByFechaCapturaAscIdAsc(usuarioId, "smartwatch");
    }

    public java.util.Optional<Biometria> obtenerUltimaPrueba(Long usuarioId) {
        return repository.findTopByUsuarioIdAndOrigenOrderByFechaCapturaDescIdDesc(usuarioId, "esp32_simulado");
    }

    public List<Biometria> obtenerHistorialPrueba(Long usuarioId) {
        return repository.findByUsuarioIdAndOrigenOrderByFechaCapturaAscIdAsc(usuarioId, "esp32_simulado");
    }
}
