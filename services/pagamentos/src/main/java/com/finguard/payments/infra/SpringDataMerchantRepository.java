package com.finguard.payments.infra;

import com.finguard.payments.domain.Merchant;
import com.finguard.payments.domain.MerchantRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Implementação da porta pelo Spring Data: save e findById da porta têm a mesma assinatura
 * (após o erasure) dos métodos do JpaRepository, então não é preciso classe adaptadora.
 * O código de negócio injeta MerchantRepository, nunca esta interface.
 */
interface SpringDataMerchantRepository extends JpaRepository<Merchant, UUID>, MerchantRepository {
}
