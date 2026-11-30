package com.aurasync.aura;

import java.util.List;
import java.util.Optional;

import com.aurasync.aura.config.SecurityConfig;
import com.aurasync.aura.controller.AuthController;
import com.aurasync.aura.controller.BiometriaController;
import com.aurasync.aura.controller.DispositivoController;
import com.aurasync.aura.controller.SoporteController;
import com.aurasync.aura.entity.Dispositivo;
import com.aurasync.aura.entity.Usuario;
import com.aurasync.aura.repository.DispositivoRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import com.aurasync.aura.service.AuthService;
import com.aurasync.aura.service.BiometriaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, BiometriaController.class,
        DispositivoController.class, SoporteController.class})
@Import(SecurityConfig.class)
class AutenticacionPersistenciaTest {
    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private AuthService auth;
    @MockitoBean
    private BiometriaService biometria;

    @Test
    void laSesionSoloDaAccesoASuCuentaYSeInvalidaAlSalir() throws Exception {
        mvc.perform(get("/api/biometria/usuario/42")).andExpect(status().isUnauthorized());

        var usuario = new Usuario();
        usuario.setId(42L);
        usuario.setNombre("Aura");
        usuario.setCorreo("aura@example.com");
        when(auth.autenticar("aura@example.com", "password123")).thenReturn(Optional.of(usuario));

        var login = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("""
                        {"correo":"aura@example.com","password":"password123"}
                        """))
                .andExpect(status().isOk()).andReturn();
        var sesion = (MockHttpSession) login.getRequest().getSession(false);
        mvc.perform(get("/api/biometria/usuario/42").session(sesion)).andExpect(status().isOk());
        mvc.perform(get("/api/biometria/usuario/43").session(sesion)).andExpect(status().isForbidden());
        mvc.perform(get("/api/biometria/usuario/42").param("pruebaEsp32", "true").session(sesion))
                .andExpect(status().isOk());
        verify(biometria).obtenerHistorialPrueba(42L);
        mvc.perform(get("/api/biometria/usuario/43/ultima").param("pruebaEsp32", "true").session(sesion))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").session(sesion)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").session(sesion)
                .header("X-CSRF-TOKEN", login.getResponse().getHeader("X-CSRF-TOKEN")))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/biometria/usuario/42")).andExpect(status().isUnauthorized());
    }

    @MockitoBean
    private JdbcTemplate jdbc;
    @MockitoBean
    private DispositivoRepository dispositivos;

    @Test
    void soporteYRegistroBleUsanLaSesionYElRegistroConservaElId() throws Exception {
        mvc.perform(get("/api/soporte/faq")).andExpect(status().isUnauthorized());

        var usuario = new Usuario();
        usuario.setId(42L);
        usuario.setNombre("Aura");
        usuario.setCorreo("aura@example.com");
        when(auth.autenticar("aura@example.com", "password123")).thenReturn(Optional.of(usuario));
        var login = mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("""
                        {"correo":"aura@example.com","password":"password123"}
                        """))
                .andExpect(status().isOk()).andReturn();
        var sesion = (MockHttpSession) login.getRequest().getSession(false);
        var csrf = login.getResponse().getHeader("X-CSRF-TOKEN");

        when(jdbc.query(contains("from public.soporte_faq"),
                org.mockito.ArgumentMatchers.<RowMapper<SoporteController.Pregunta>>any()))
                .thenReturn(List.of(new SoporteController.Pregunta("ble", "Bluetooth", "Abre Dispositivos")));
        mvc.perform(get("/api/soporte/faq").session(sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].pregunta").value("Bluetooth"));

        var reloj = new Dispositivo();
        reloj.setId(9L);
        reloj.setNombre("Demo");
        reloj.setTipo("Smartwatch");
        reloj.setEstado("Vinculado");
        when(jdbc.queryForObject(anyString(), eq(Long.class), eq(42L), eq("Demo"), eq("AA:BB")))
                .thenReturn(9L);
        when(dispositivos.findById(9L)).thenReturn(Optional.of(reloj));

        for (int intento = 0; intento < 2; intento++) {
            mvc.perform(post("/api/dispositivos/smartwatch").session(sesion).header("X-CSRF-TOKEN", csrf)
                    .contentType("application/json").content("""
                            {"nombre":"Demo","identificadorBle":"AA:BB"}
                            """))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(9));
        }
        verify(jdbc, times(2)).queryForObject(
                contains("on conflict (usuario_id, identificador_ble)"), eq(Long.class),
                eq(42L), eq("Demo"), eq("AA:BB"));
    }
}
