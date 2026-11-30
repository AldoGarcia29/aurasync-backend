package com.aurasync.aura.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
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

    @GetMapping("/usuario/{usuarioId}/ultima")
    public ResponseEntity<Biometria> obtenerUltima(
            @PathVariable Long usuarioId, @AuthenticationPrincipal Long cuenta
    ) {
        if (!cuenta.equals(usuarioId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return ResponseEntity.ok(
                service.obtenerUltimaLectura(cuenta)
        );
    }

    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<List<Biometria>> obtenerHistorial(
            @PathVariable Long usuarioId, @AuthenticationPrincipal Long cuenta
    ) {
        if (!cuenta.equals(usuarioId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return ResponseEntity.ok(
                service.obtenerHistorial(cuenta)
        );
    }
}