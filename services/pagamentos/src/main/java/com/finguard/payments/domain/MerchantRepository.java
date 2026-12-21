package com.finguard.payments.domain;

import java.util.Optional;
import java.util.UUID;

/**
 * Porta de persistência de lojistas (ADR-0007): o domínio declara só o que usa.
 * As assinaturas seguem o Spring Data, que implementa esta interface em infra.
 */
public interface MerchantRepository {

    Merchant save(Merchant merchant);

    Optional<Merchant> findById(UUID id);
}
