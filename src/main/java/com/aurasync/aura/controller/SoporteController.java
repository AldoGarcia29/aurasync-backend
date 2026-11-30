package com.aurasync.aura.controller;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SoporteController {
    private final JdbcTemplate jdbc;

    public SoporteController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Pregunta(String clave, String pregunta, String respuesta) {}

    @GetMapping("/api/soporte/faq")
    public List<Pregunta> consultar() {
        return jdbc.query("""
                select clave, pregunta, respuesta from public.soporte_faq
                where activa order by orden, clave
                """, (rs, row) -> new Pregunta(rs.getString("clave"),
                rs.getString("pregunta"), rs.getString("respuesta")));
    }
}
