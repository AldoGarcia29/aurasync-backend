package com.aurasync.aura.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.aurasync.aura.entity.Notificacion;

@Repository
public interface NotificacionRepository
        extends JpaRepository<Notificacion, Long> {

    @Query("""
            select n from Notificacion n
            where n.usuarioId = :usuarioId and n.leida = false and n.eventoUuid is not null
              and exists (select b.id from Biometria b where b.id = n.biometriaId
                  and b.usuarioId = n.usuarioId and b.origen = 'smartwatch')
            order by n.fecha desc
            """)
    List<Notificacion> pendientesDelReloj(Long usuarioId);

    Optional<Notificacion>
    findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );
    List<Notificacion> findByUsuarioIdAndEventoUuidIsNotNullOrderByFechaDesc(Long usuarioId);
}