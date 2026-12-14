package com.example.app.rolerequest;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RoleRequestRepository extends JpaRepository<RoleRequest, Long> {

    boolean existsByUserIdAndStatus(Long userId, String status);

    /** Najnoviji zahtjev korisnika, za prikaz njegova stanja na profilu. */
    Optional<RoleRequest> findFirstByUserIdOrderByRequestedAtDescIdDesc(Long userId);

    /** Svi zahtjevi za administratora: najprije oni koji čekaju odluku, zatim od najnovijeg. */
    @Query("select r from RoleRequest r join fetch r.user u join fetch u.role left join fetch r.processedBy "
            + "order by case when r.status = '" + RoleRequest.PENDING + "' then 0 else 1 end, "
            + "r.requestedAt desc, r.id desc")
    List<RoleRequest> findAllForAdmin();

    /** Zahtjev zaključan do kraja transakcije, da ga dva administratora ne obrade istovremeno. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RoleRequest r where r.id = :id")
    Optional<RoleRequest> findByIdForUpdate(@Param("id") Long id);
}
