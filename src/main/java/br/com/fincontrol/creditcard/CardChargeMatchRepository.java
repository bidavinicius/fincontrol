package br.com.fincontrol.creditcard;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CardChargeMatchRepository extends JpaRepository<CardChargeMatch, UUID> {
    boolean existsByManualChargeIdAndImportedChargeId(UUID manualChargeId, UUID importedChargeId);
    List<CardChargeMatch> findAllByStatusOrderByCreatedAtAsc(String status);
}
