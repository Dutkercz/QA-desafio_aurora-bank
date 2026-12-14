package com.db.ar.cristian.aurora_api_test.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ClientRequest(
        String nome,
        String cpf,
        String email,
        LocalDate dataNascimento,
        BigDecimal rendaMensal,
        String senha) {
}
