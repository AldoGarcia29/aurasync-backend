package com.aurasync.aura;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import com.aurasync.aura.controller.NotificacionController;
import com.aurasync.aura.entity.Biometria;
import com.aurasync.aura.entity.Notificacion;
import com.aurasync.aura.repository.BiometriaRepository;
import com.aurasync.aura.repository.NotificacionRepository;
import com.aurasync.aura.service.BiometriaService;
import com.aurasync.aura.service.NotificacionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BiometriaPersistenciaTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final BiometriaRepository lecturas = mock(BiometriaRepository.class);
    private final NotificacionRepository avisos = mock(NotificacionRepository.class);
    private final BiometriaService service = new BiometriaService(
            lecturas, new NotificacionService(avisos), jdbc);

    @Test
    void reintentoConservaOrigenFechaYGeneraUnSoloAviso() {
        UUID uuid = UUID.randomUUID();
        OffsetDateTime captura = OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1);
        var request = new BiometriaService.Lectura(8L, uuid, captura, 106, null, null, null);
        var guardada = new AtomicReference<Biometria>();
        when(jdbc.queryForList(anyString(), eq(Long.class), eq(8L), eq(4L))).thenReturn(List.of(8L));
        when(lecturas.findByUsuarioIdAndLecturaUuid(4L, uuid))
                .thenAnswer(invocation -> Optional.ofNullable(guardada.get()));
        when(lecturas.save(any(Biometria.class))).thenAnswer(invocation -> {
            guardada.set(invocation.getArgument(0));
            return guardada.get();
        });

        var primera = service.guardar(4L, request);
        assertSame(primera, service.guardar(4L, request));
        assertEquals("smartwatch", primera.getOrigen());
        assertEquals(captura, primera.getFechaCaptura());
        assertNull(primera.getPasos());
        assertNull(primera.getHorasSueno());
        verify(lecturas).save(any(Biometria.class));

        var aviso = ArgumentCaptor.forClass(Notificacion.class);
        verify(avisos).save(aviso.capture());
        assertEquals(uuid, aviso.getValue().getEventoUuid());
        assertEquals("ALTA", aviso.getValue().getPrioridad());

        assertThrows(ResponseStatusException.class, () -> service.guardar(5L, request));
    }

    @Test
    void pruebaEsp32PersisteBpmYEmiteUnaAlertaPorEpisodio() {
        var fecha = OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1);
        var inicio = new BiometriaService.LecturaEsp32("AA:BB", UUID.randomUUID(), fecha, 110, 1042, 25, new BigDecimal("7.5"), true);
        var continuo = new BiometriaService.LecturaEsp32("AA:BB", UUID.randomUUID(), fecha, 112, null, null, null, false);
        var normal = new BiometriaService.LecturaEsp32("AA:BB", UUID.randomUUID(), fecha, 92, 2, null, new BigDecimal("3.5"), true);
        var guardadas = new java.util.HashMap<UUID, Biometria>();
        when(jdbc.queryForList(anyString(), eq(Long.class), eq("AA:BB"), eq(4L))).thenReturn(List.of(8L));
        when(jdbc.queryForList(anyString(), eq(Long.class), eq(8L), eq(4L))).thenReturn(List.of(8L));
        when(lecturas.findByUsuarioIdAndLecturaUuid(eq(4L), any(UUID.class)))
                .thenAnswer(invocation -> Optional.ofNullable(guardadas.get(invocation.getArgument(1))));
        when(lecturas.save(any(Biometria.class))).thenAnswer(invocation -> {
            Biometria lectura = invocation.getArgument(0);
            guardadas.put(lectura.getLecturaUuid(), lectura);
            return lectura;
        });

        var primera = service.guardarPrueba(4L, inicio);
        assertSame(primera, service.guardarPrueba(4L, inicio));
        assertEquals("esp32_simulado", primera.getOrigen());
        assertEquals(fecha, primera.getFechaCaptura());
        assertEquals(110, primera.getRitmoCardiaco());
        assertEquals(1042, primera.getPasos());
        assertEquals(25, primera.getActividadMinutos());
        assertEquals(new BigDecimal("7.5"), primera.getHorasSueno());
        var sinMetricas = service.guardarPrueba(4L, continuo);
        assertNull(sinMetricas.getPasos());
        assertNull(sinMetricas.getActividadMinutos());
        assertNull(sinMetricas.getHorasSueno());
        service.guardarPrueba(4L, normal);
        verify(lecturas, times(3)).save(any(Biometria.class));
        verify(avisos).save(argThat(aviso -> inicio.lecturaUuid().equals(aviso.getEventoUuid())
                && aviso.getFecha().equals(fecha.toLocalDateTime())
                && aviso.getMensaje().contains("110 lpm")
                && Boolean.FALSE.equals(aviso.getLeida())));
        verifyNoMoreInteractions(avisos);
        assertThrows(ResponseStatusException.class, () -> service.guardarPrueba(5L, inicio));
    }

    @Test
    void campanaConsultaYMarcaAvisoSoloEnLaCuentaPropietaria() {
        var aviso = new Notificacion();
        aviso.setEventoUuid(UUID.randomUUID());
        when(avisos.findByUsuarioIdAndEventoUuidIsNotNullOrderByFechaDesc(4L))
                .thenReturn(List.of(aviso));
        when(avisos.findByIdAndUsuarioId(12L, 4L)).thenReturn(Optional.of(aviso));

        var controller = new NotificacionController(avisos);
        assertThrows(ResponseStatusException.class, () -> controller.marcarLeida(5L, 12L));
        assertFalse(controller.consultar(4L).getFirst().getLeida());
        controller.marcarLeida(4L, 12L);
        assertTrue(controller.consultar(4L).getFirst().getLeida());
    }

    @Test
    void unBpmEnRangoSinPasosNiSuenoNoGeneraAvisos() {
        var lectura = new Biometria();
        lectura.setRitmoCardiaco(75);
        assertNull(new NotificacionService(avisos).crearDesdeBiometria(lectura));
        verifyNoInteractions(avisos);
    }
}
