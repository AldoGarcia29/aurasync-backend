package com.aurasync.aura.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import com.aurasync.aura.entity.Biometria;
import com.aurasync.aura.service.BiometriaService;

@RestController
@RequestMapping("/api/biometria")
public class BiometriaController {

    private final BiometriaService service;

    public BiometriaController(
            BiometriaService service
    ) {
        this.service = service;
    }

    @PostMapping
    public Biometria guardar(@AuthenticationPrincipal Long cuenta,
                             @jakarta.validation.Valid @RequestBody BiometriaService.Lectura lectura) {
        return service.guardar(cuenta, lectura);
    }

    @PostMapping("/prueba-esp32")
    public Biometria guardarPrueba(@AuthenticationPrincipal Long cuenta,
            @jakarta.validation.Valid @RequestBody BiometriaService.LecturaEsp32 lectura) {
        return service.guardarPrueba(cuenta, lectura);
    }

    @GetMapping("/usuario/{usuarioId}/ultima")
    public ResponseEntity<Biometria> obtenerUltima(
            @PathVariable Long usuarioId, @AuthenticationPrincipal Long cuenta,
            @RequestParam(defaultValue = "false") boolean pruebaEsp32
    ) {
        if (!cuenta.equals(usuarioId)) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        }
        return ResponseEntity.of(pruebaEsp32 ? service.obtenerUltimaPrueba(cuenta) : service.obtenerUltimaLectura(cuenta));
    }

    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<List<Biometria>> obtenerHistorial(
            @PathVariable Long usuarioId, @AuthenticationPrincipal Long cuenta,
            @RequestParam(defaultValue = "false") boolean pruebaEsp32
    ) {
        if (!cuenta.equals(usuarioId)) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        }
        return ResponseEntity.ok(
                pruebaEsp32 ? service.obtenerHistorialPrueba(cuenta) : service.obtenerHistorial(cuenta)
        );
    }
}